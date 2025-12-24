package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.core.JsonProcessingException;
import edu.hm.dako.ApiClient;
import edu.hm.dako.ApiException;
import edu.hm.dako.CheckoutServiceApi;
import edu.hm.dako.ecommerce.messaging.KafkaService;
import edu.hm.dako.ecommerce.persistence.BasketEntity;
import edu.hm.dako.ecommerce.persistence.BasketMapper;
import edu.hm.dako.ecommerce.persistence.DBService;
import edu.hm.dako.model.*;
import edu.hm.dako.payment.PaymentServiceApi;
import edu.hm.dako.payment.model.Transaction;
import edu.hm.dako.product.ProductServiceApi;
import edu.hm.dako.product.model.Reservation;
import edu.hm.dako.product.model.ReservationItem;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Implements the REST endpoints defined in checkout-openapi.yaml.
 *
 * <p>
 * Responsibilities:
 * <ul>
 *   <li>Validate incoming baskets and JWT tokens</li>
 *   <li>Call Product Service to reserve stock</li>
 *   <li>Call Payment Service to create a transaction</li>
 *   <li>Persist the basket including a price snapshot</li>
 *   <li>Publish a basket-created event for the Order Service</li>
 * </ul>
 * </p>
 */
@ApplicationScoped
public class CheckoutService implements CheckoutServiceApi {

    private static final Logger LOGGER = Logger.getLogger(CheckoutService.class.getName());
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String ROLE_ORDER_SERVICE = "order-service";

    @Inject
    private JsonWebToken jwt;

    @Inject
    private SecurityIdentity identity;

    @Inject
    private KafkaService kafkaService;

    @Inject
    private DBService dbService;

    @Inject
    private BasketMapper basketMapper;

    /**
     * Creates and persists a new basket for the authenticated user.
     *
     * <p>Phase 3 flow:</p>
     * <ol>
     *   <li>Validate JWT and basket payload</li>
     *   <li>Derive user_id from JWT</li>
     *   <li>Reserve products via Product Service</li>
     *   <li>Map Basket + Reservation to BasketEntity (including price snapshot)</li>
     *   <li>Create payment transaction via Payment Service using total_price</li>
     *   <li>Persist basket including reservation_id and payment_id</li>
     *   <li>Emit a BASKET_CREATED event</li>
     * </ol>
     *
     * @param basket                   incoming basket from the request
     * @param authorizationHeaderValue Authorization header (Bearer token)
     * @return the stored basket as API model
     */
    @Override
    @Transactional
    public Basket initializeBasket(final Basket basket,
                                   final String authorizationHeaderValue) {

        // 1) Security + Payload prüfen
        validateToken(authorizationHeaderValue);
        validateBasket(basket);

        // 2) userId aus JWT holen
        final UUID userId = getUserId();

        // 3) Product-Service Client bauen
        final ProductServiceApi productServiceApi =
                getProductServiceApi(authorizationHeaderValue);

        // 4) Reservation beim Product-Service anlegen
        final Reservation reservation;
        try {
            reservation = createReservation(basket, productServiceApi);
        } catch (ApiException e) {
            throwProblem(
                    Response.Status.CONFLICT,
                    "Product reservation failed",
                    "Could not reserve product stock: " + e.getMessage()
            );
            return null; // wird durch throwProblem ohnehin nie erreicht
        }

        // 5) BasketEntity aus Basket + Reservation bauen (paymentId noch null)
        BasketEntity basketEntity =
                basketMapper.toBasketEntity(basket, userId, reservation, null);

        // 6) Payment-Service Client + Transaction anlegen
        final double totalAmount = basketEntity.getTotalPrice();
        final PaymentServiceApi paymentServiceApi =
                getPaymentServiceApi(authorizationHeaderValue);

        final Transaction transaction;
        try {
            Transaction txRequest = new Transaction();
            txRequest.setAmount(totalAmount);
            transaction = paymentServiceApi.createTransaction(txRequest);
        } catch (ApiException e) {
            LOGGER.log(Level.SEVERE,
                    "PaymentService createTransaction failed. Code=" + e.getCode()
                            + ", body=" + e.getResponseBody(), e);

            throwProblem(
                    Response.Status.SERVICE_UNAVAILABLE,
                    "Payment failed",
                    "Could not create payment transaction: " + e.getResponseBody()
            );
            return null;
        }

        // 7) payment_id ins Entity schreiben
        basketEntity.setPaymentId(transaction.getTransactionId());

        // 8) Basket speichern
        dbService.createBasket(basketEntity);

        // 9) Für Response und Kafka zurück in API-Model mappen
        Basket result = basketMapper.toBasket(basketEntity);
        sendMessage(result);

        return result;
    }

    /**
     * Retrieves a basket for the Order Service.
     *
     * <p>
     * Only callers with the {@code order-service} role are allowed to access
     * stored baskets. The basket contains a price snapshot that was frozen at
     * checkout time.
     * </p>
     *
     * @param basketId                 ID of the requested basket
     * @param authorizationHeaderValue Authorization header (Bearer token)
     * @return the stored basket as API model
     */
    @Override
    @Transactional(Transactional.TxType.SUPPORTS)
    public Basket getBasket(final UUID basketId, final String authorizationHeaderValue) {

        validateToken(authorizationHeaderValue);

        if (!verifyOrderServiceRole()) {
            throwProblem(
                    Response.Status.FORBIDDEN,
                    "Forbidden",
                    "Only the Order Service is allowed to access baskets"
            );
        }

        BasketEntity basketEntity = dbService.getBasket(basketId);
        if (basketEntity == null) {
            throwProblem(
                    Response.Status.NOT_FOUND,
                    "Not Found",
                    "Basket not found for ID: " + basketId
            );
        }

        return basketMapper.toBasket(basketEntity);
    }

    /**
     * Validates the Authorization header and ensures that an authenticated identity is present.
     *
     * @param authorizationHeaderValue header of the incoming request
     */
    private void validateToken(final String authorizationHeaderValue) {

        if (authorizationHeaderValue == null || authorizationHeaderValue.isBlank()) {
            LOGGER.warning("validateToken: Missing or blank Authorization header");
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized",
                    "Missing Authorization header");
            return;
        }

        if (!authorizationHeaderValue.startsWith(BEARER_PREFIX)) {
            LOGGER.warning("validateToken: Authorization header does not start with 'Bearer '");
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized",
                    "Authorization header must start with 'Bearer '");
            return;
        }

        final String token = authorizationHeaderValue.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            LOGGER.warning("validateToken: Bearer token is empty");
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized",
                    "Bearer token is empty");
            return;
        }

        if (!verifyThatUserIsLoggedIn()) {
            LOGGER.warning("validateToken: SecurityIdentity is anonymous or has no principal – token invalid or expired");
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized",
                    "Invalid or expired token");
        }
    }

    /**
     * Validates the structure of an incoming basket payload.
     *
     * <p>
     * The client must provide at least one basket_item, each with a product
     * containing a product_id and a positive amount. All other product fields
     * (name, price, ...) are read-only and will be filled later from the
     * Product Service reservation.
     * </p>
     *
     * @param basket basket to validate
     */
    private void validateBasket(final Basket basket) {

        if (basket == null) {
            throwProblem(
                    Response.Status.BAD_REQUEST,
                    "Invalid basket",
                    "Basket payload must not be null"
            );
            return;
        }

        final List<BasketItem> basketItems = basket.getBasketItems();
        if (basketItems == null || basketItems.isEmpty()) {
            throwProblem(
                    Response.Status.BAD_REQUEST,
                    "Invalid basket",
                    "basket_items must not be empty"
            );
            return;
        }

        for (BasketItem basketItem : basketItems) {
            if (basketItem == null) {
                throwProblem(
                        Response.Status.BAD_REQUEST,
                        "Invalid basket",
                        "basket_items must not contain null entries"
                );
                return;
            }

            final Product product = basketItem.getProduct();
            if (product == null || product.getProductId() == null) {
                throwProblem(
                        Response.Status.BAD_REQUEST,
                        "Invalid basket",
                        "Each basket_item must contain a product with product_id"
                );
                return;
            }

            if (basketItem.getAmount() <= 0) {
                throwProblem(
                        Response.Status.BAD_REQUEST,
                        "Invalid basket",
                        "basket_item amount must be greater than 0"
                );
                return;
            }
        }
    }

    /**
     * Builds a Reservation from the incoming Basket and calls the Product Service
     * to reserve stock and enrich the items with product details.
     *
     * @param basket            incoming basket
     * @param productServiceApi client for the Product Service
     * @return created Reservation as returned by the Product Service
     * @throws ApiException if the Product Service call fails
     */
    private Reservation createReservation(
            final Basket basket,
            final ProductServiceApi productServiceApi) throws ApiException {

        Reservation reservation = new Reservation();

        if (basket.getBasketItems() != null) {
            for (BasketItem item : basket.getBasketItems()) {
                ReservationItem resItem = new ReservationItem();
                resItem.setProductId(item.getProduct().getProductId());
                resItem.setQuantity(item.getAmount());
                reservation.addItemsItem(resItem);
            }
        }

        return productServiceApi.reserveProducts(reservation);
    }

    /**
     * Creates a Problem response and throws it as a WebApplicationException.
     *
     * <p>
     * The method builds a Problem object including status, title and detail
     * information and embeds it into the HTTP response. It always stops
     * request processing by throwing the exception.
     * </p>
     *
     * @param status the HTTP status code to return
     * @param title  short summary describing the error condition
     * @param detail detailed explanation intended for the client
     * @throws WebApplicationException always thrown with the Problem payload
     */
    private void throwProblem(final Response.Status status, final String title, final String detail) {
        Problem problem = new Problem();
        problem.setStatus(status.getStatusCode());
        problem.setTitle(title);
        problem.setDetail(detail);
        problem.setInstance("http://localhost:8083/");

        throw new WebApplicationException(
                detail,
                Response.status(status).entity(problem).build()
        );
    }

    private boolean verifyThatUserIsLoggedIn() {
        return identity != null
                && !identity.isAnonymous()
                && identity.getPrincipal() != null
                && identity.getPrincipal().getName() != null;
    }

    private boolean verifyOrderServiceRole() {
        return verifyThatUserIsLoggedIn() && identity.hasRole(ROLE_ORDER_SERVICE);
    }

    /**
     * Extracts the user ID from the JWT subject.
     *
     * @return the authenticated user's UUID
     */
    private UUID getUserId() {
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException e) {
            throwProblem(
                    Response.Status.UNAUTHORIZED,
                    "Invalid Token",
                    "Token subject is not a valid UUID"
            );
            // unreachable
            return null;
        }
    }

    /**
     * Publishes a basket creation event to Kafka.
     *
     * @param basket the created basket
     */
    private void sendMessage(final Basket basket) {
        try {
            BasketEvent event = new BasketEvent();
            event.setBasketId(basket.getBasketId());
            event.setEventType("BASKET_CREATED");

            kafkaService.publishEvent(event);
            LOGGER.info("BasketEvent published for basketId=" + basket.getBasketId());

        } catch (JsonProcessingException e) {
            LOGGER.log(Level.SEVERE, "Could not publish basket event", e);
        }
    }

    /**
     * Creates a PaymentServiceApi client with Authorization header and base path.
     *
     * @param authorizationHeaderValue incoming Authorization header
     * @return configured PaymentServiceApi client
     */
    private PaymentServiceApi getPaymentServiceApi(final String authorizationHeaderValue) {
        String paymentServiceBasePath = "http://localhost:8081/";
        ApiClient apiClient = getApiClient(paymentServiceBasePath, authorizationHeaderValue);
        return new PaymentServiceApi(apiClient);
    }

    /**
     * Creates a ProductServiceApi client with Authorization header and base path.
     *
     * @param authorizationHeaderValue incoming Authorization header
     * @return configured ProductServiceApi client
     */
    private ProductServiceApi getProductServiceApi(final String authorizationHeaderValue) {
        String productServiceBasePath = "http://localhost:8082/";
        ApiClient apiClient = getApiClient(productServiceBasePath, authorizationHeaderValue);
        return new ProductServiceApi(apiClient);
    }

    /**
     * Helper to configure a shared ApiClient instance with base path and Authorization header.
     *
     * @param basePath                 service base URL
     * @param authorizationHeaderValue incoming Authorization header
     * @return configured ApiClient
     */
    private ApiClient getApiClient(final String basePath, final String authorizationHeaderValue) {
        ApiClient apiClient = new ApiClient();
        apiClient.addDefaultHeader("Authorization", authorizationHeaderValue);
        apiClient.setBasePath(basePath);
        return apiClient;
    }
}