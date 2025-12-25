package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.core.JsonProcessingException;
import edu.hm.dako.ApiClient;
import edu.hm.dako.ApiException;
import edu.hm.dako.CheckoutServiceApi;
import edu.hm.dako.ecommerce.messaging.KafkaService;
import edu.hm.dako.ecommerce.persistence.BasketEntity;
import edu.hm.dako.ecommerce.persistence.BasketMapper;
import edu.hm.dako.ecommerce.persistence.DBService;
import edu.hm.dako.model.Basket;
import edu.hm.dako.model.BasketEvent;
import edu.hm.dako.model.BasketItem;
import edu.hm.dako.model.Problem;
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
     * @param basket                   incoming Basket from request
     * @param authorizationHeaderValue Authorization header (Bearer token)
     * @return stored basket including reservation_id and payment_id
     */
    @Override
    @Transactional
    public Basket initializeBasket(final Basket basket,
                                   final String authorizationHeaderValue) {

        validateToken(authorizationHeaderValue);
        validateBasket(basket);

        final UUID userId = getUserId();

        // 1) Reserve stock and receive snapshot data (name/price/...)
        final Reservation reservation;
        try {
            reservation = createReservation(basket, getProductServiceApi(authorizationHeaderValue));
        } catch (ApiException e) {
            logUpstreamError("ProductService.reserveProducts", e);
            throwProblem(mapUpstreamToCheckoutStatus(e),
                    "Product reservation failed",
                    "Could not reserve product stock: " + safeBody(e));
            return null;
        }

        if (reservation == null || reservation.getReservationId() == null) {
            throwProblem(Response.Status.SERVICE_UNAVAILABLE,
                    "Invalid reservation response",
                    "Product Service did not return a reservation_id");
            return null;
        }

        // 2) Validate snapshot completeness (prevents mapper NPE with primitive doubles)
        try {
            basketMapper.assertReservationSnapshotComplete(basket, reservation);
        } catch (IllegalStateException ex) {
            throwProblem(Response.Status.SERVICE_UNAVAILABLE,
                    "Invalid reservation snapshot",
                    ex.getMessage());
            return null;
        }

        // 3) Calculate total amount and pay
        final double totalAmount;
        try {
            totalAmount = basketMapper.calculateTotalAmountFromReservation(basket, reservation);
        } catch (IllegalStateException ex) {
            throwProblem(Response.Status.SERVICE_UNAVAILABLE,
                    "Pricing data missing",
                    ex.getMessage());
            return null;
        }

        if (totalAmount <= 0) {
            throwProblem(Response.Status.CONFLICT,
                    "Invalid total",
                    "Total amount must be > 0");
            return null;
        }

        final Transaction transaction;
        try {
            Transaction txRequest = new Transaction();
            txRequest.setUserId(userId);
            txRequest.setAmount(totalAmount);
            transaction = getPaymentServiceApi(authorizationHeaderValue).createTransaction(txRequest);
        } catch (ApiException e) {
            logUpstreamError("PaymentService.createTransaction", e);
            throwProblem(mapUpstreamToCheckoutStatus(e),
                    "Payment failed",
                    "Payment was rejected: " + safeBody(e));
            return null;
        }

        if (transaction == null || transaction.getTransactionId() == null) {
            throwProblem(Response.Status.SERVICE_UNAVAILABLE,
                    "Invalid payment response",
                    "Payment Service did not return a transaction_id");
            return null;
        }

        // 4) Persist basket (IDs are set here in the service, as requested)
        final BasketEntity entity;
        try {
            entity = basketMapper.toBasketEntity(basket, userId, reservation);
            entity.setReservationId(reservation.getReservationId());
            entity.setPaymentId(transaction.getTransactionId());
            entity.setTotalPrice(totalAmount);
            dbService.createBasket(entity);
        } catch (RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "Persisting basket failed", ex);
            throwProblem(Response.Status.SERVICE_UNAVAILABLE,
                    "Persistence failed",
                    "Could not store basket");
            return null;
        }

        // 5) Respond + best-effort Kafka event
        final Basket result = basketMapper.toBasket(entity);
        sendMessageBestEffort(result);

        return result;
    }

    /**
     * Retrieves a basket for the Order Service.
     *
     * @param basketId                 basket id
     * @param authorizationHeaderValue Authorization header (Bearer token)
     * @return stored basket
     */
    @Override
    @Transactional(Transactional.TxType.SUPPORTS)
    public Basket getBasket(final UUID basketId, final String authorizationHeaderValue) {

        validateToken(authorizationHeaderValue);

        if (!verifyOrderServiceRole()) {
            throwProblem(Response.Status.FORBIDDEN,
                    "Forbidden",
                    "Only the Order Service is allowed to access baskets");
        }

        BasketEntity basketEntity = dbService.getBasket(basketId);
        if (basketEntity == null) {
            throwProblem(Response.Status.NOT_FOUND,
                    "Not Found",
                    "Basket not found for ID: " + basketId);
        }

        return basketMapper.toBasket(basketEntity);
    }

    /**
     * Validates the Authorization header and authenticated identity.
     *
     * @param authorizationHeaderValue Authorization header
     */
    private void validateToken(final String authorizationHeaderValue) {

        if (authorizationHeaderValue == null || authorizationHeaderValue.isBlank()) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Missing Authorization header");
            return;
        }

        if (!authorizationHeaderValue.startsWith(BEARER_PREFIX)) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Authorization header must start with 'Bearer '");
            return;
        }

        String token = authorizationHeaderValue.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Bearer token is empty");
            return;
        }

        if (!verifyThatUserIsLoggedIn()) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Invalid or expired token");
        }
    }

    /**
     * Validates structure of an incoming basket payload.
     *
     * @param basket basket to validate
     */
    private void validateBasket(final Basket basket) {

        if (basket == null) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid basket", "Basket payload must not be null");
            return;
        }

        final List<BasketItem> items = basket.getBasketItems();
        if (items == null || items.isEmpty()) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid basket", "basket_items must not be empty");
            return;
        }

        for (BasketItem item : items) {
            if (item == null) {
                throwProblem(Response.Status.BAD_REQUEST, "Invalid basket", "basket_items must not contain null entries");
                return;
            }
            if (item.getAmount() == null || item.getAmount() <= 0) {
                throwProblem(Response.Status.BAD_REQUEST, "Invalid basket", "amount must be >= 1");
                return;
            }
            if (item.getProduct() == null || item.getProduct().getProductId() == null) {
                throwProblem(Response.Status.BAD_REQUEST, "Invalid basket", "product.product_id must be set");
                return;
            }
        }
    }

    /**
     * Builds a reservation request and calls Product Service.
     *
     * @param basket            incoming basket
     * @param productServiceApi configured product client
     * @return reservation response
     * @throws ApiException on upstream errors
     */
    private Reservation createReservation(final Basket basket,
                                          final ProductServiceApi productServiceApi) throws ApiException {

        Reservation reservation = new Reservation();

        for (BasketItem item : basket.getBasketItems()) {
            ReservationItem ri = new ReservationItem();
            ri.setProductId(item.getProduct().getProductId());
            ri.setQuantity(item.getAmount());
            reservation.addItemsItem(ri);
        }

        return productServiceApi.reserveProducts(reservation);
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
     * @return authenticated user UUID
     */
    private UUID getUserId() {
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException e) {
            throwProblem(Response.Status.UNAUTHORIZED, "Invalid Token", "Token subject is not a valid UUID");
            return null;
        }
    }

    /**
     * Publishes a basket-created event.
     *
     * @param basket created basket
     */
    private void sendMessageBestEffort(final Basket basket) {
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
     * Creates a Problem response and throws it.
     *
     * @param status http status
     * @param title  title of problem
     * @param detail detail message
     */
    private void throwProblem(final Response.Status status,
                              final String title,
                              final String detail) {

        Problem problem = new Problem();
        problem.setStatus(status.getStatusCode());
        problem.setTitle(title);
        problem.setDetail(detail);
        problem.setInstance("http://localhost:8083/");

        throw new WebApplicationException(detail,
                Response.status(status)
                        .entity(problem)
                        .type("application/problem+json")
                        .build());
    }

    private Response.Status mapUpstreamToCheckoutStatus(final ApiException e) {
        if (e == null) {
            return Response.Status.SERVICE_UNAVAILABLE;
        }
        if (e.getCode() == 401) {
            return Response.Status.UNAUTHORIZED;
        }
        if (e.getCode() >= 500 || e.getCode() == 0) {
            return Response.Status.SERVICE_UNAVAILABLE;
        }
        // Any other upstream 4xx is treated as business conflict for checkout
        return Response.Status.CONFLICT;
    }

    private void logUpstreamError(final String operation, final ApiException e) {
        LOGGER.log(Level.SEVERE,
                operation + " failed: code=" + e.getCode() + ", body=" + safeBody(e),
                e);
    }

    private String safeBody(final ApiException e) {
        return e.getResponseBody() != null ? e.getResponseBody() : e.getMessage();
    }

    /**
     * Creates a PaymentServiceApi client.
     *
     * @param authorizationHeaderValue Authorization header
     * @return payment client
     */
    private PaymentServiceApi getPaymentServiceApi(final String authorizationHeaderValue) {
        String paymentServiceBasePath = "http://localhost:8081/";
        ApiClient apiClient = getApiClient(paymentServiceBasePath, authorizationHeaderValue);
        return new PaymentServiceApi(apiClient);
    }

    /**
     * Creates a ProductServiceApi client.
     *
     * @param authorizationHeaderValue Authorization header
     * @return product client
     */
    private ProductServiceApi getProductServiceApi(final String authorizationHeaderValue) {
        String productServiceBasePath = "http://localhost:8082/";
        ApiClient apiClient = getApiClient(productServiceBasePath, authorizationHeaderValue);
        return new ProductServiceApi(apiClient);
    }

    /**
     * Configures an ApiClient with base path and Authorization header.
     *
     * @param basePath                 service base URL
     * @param authorizationHeaderValue Authorization header
     * @return configured ApiClient
     */
    private ApiClient getApiClient(final String basePath,
                                   final String authorizationHeaderValue) {
        ApiClient apiClient = new ApiClient();
        apiClient.addDefaultHeader("Authorization", authorizationHeaderValue);
        apiClient.setBasePath(basePath);
        return apiClient;
    }
}