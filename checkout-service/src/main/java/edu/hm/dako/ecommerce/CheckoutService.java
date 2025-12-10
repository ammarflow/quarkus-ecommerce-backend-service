package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.core.JsonProcessingException;
import edu.hm.dako.CheckoutServiceApi;
import edu.hm.dako.model.*;
import edu.hm.dako.payment.model.Transaction;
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
 * This class implements the REST endpoints described in the
 * src/main/resources/checkout-openapi.yaml Open API specification.
 */
@ApplicationScoped
public class CheckoutService implements CheckoutServiceApi {

    private static final Logger LOGGER = Logger.getLogger(CheckoutService.class.getName());
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String ROLE_ORDER_SERVICE = "orderservice";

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
     * @param basket                   incoming basket from the request
     * @param authorizationHeaderValue authorization header of the caller
     * @return the stored basket
     */
    @Override
    @Transactional
    public Basket initializeBasket(final Basket basket, final String authorizationHeaderValue) {

        validateToken(authorizationHeaderValue);
        validateBasket(basket);

        UUID userId = getUserId();

        Reservation dummyReservation = mockReserveProducts();

        Transaction dummyTransaction = mockCreateTransaction();

        BasketEntity basketEntity = basketMapper.toBasketEntity(basket, userId, dummyReservation, dummyTransaction);

        dbService.createBasket(basketEntity);

        Basket result = basketMapper.toBasket(basketEntity);
        sendMessage(result);

        return result;
    }

    /**
     * Retrieves a basket for the Order Service.
     *
     * @param basketId                 ID of the requested basket
     * @param authorizationHeaderValue authorization header of the caller
     * @return the stored basket
     */
    @Override
    @Transactional(Transactional.TxType.SUPPORTS)
    public Basket getBasket(final UUID basketId, final String authorizationHeaderValue) {

        validateToken(authorizationHeaderValue);

        if (!verifyOrderServiceRole()) {
            throwProblem(Response.Status.FORBIDDEN, "Forbidden", "Order Service not allowed to access baskets");
        }

        BasketEntity basketEntity = dbService.getBasket(basketId);
        if (basketEntity == null) {
            throwProblem(Response.Status.NOT_FOUND, "Not Found", "Basket not found for ID: " + basketId);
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
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Missing Authorization header");
            return;
        }

        if (!authorizationHeaderValue.startsWith(BEARER_PREFIX)) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized",
                    "Authorization header must start with 'Bearer '");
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
     * Validates the structure of an incoming basket.
     *
     * @param basket basket to validate
     */
    private void validateBasket(final Basket basket) {

        if (basket == null) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid basket", "Basket payload must not be null");
            return;
        }

        List<BasketItem> items = basket.getBasketItems();
        if (items == null || items.isEmpty()) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid basket", "basket_items must not be empty");
            return;
        }

        for (BasketItem item : items) {
            if (item == null) {
                throwProblem(Response.Status.BAD_REQUEST, "Invalid basket", "basket_items must not contain null entries");
                return;
            }

            Product product = item.getProduct();
            if (product == null || product.getProductId() == null) {
                throwProblem(Response.Status.BAD_REQUEST, "Invalid basket",
                        "Each basket_item must contain a product with product_id");
                return;
            }

            if (item.getAmount() <= 0) {
                throwProblem(Response.Status.BAD_REQUEST, "Invalid basket",
                        "basket_item amount must be greater than 0");
                return;
            }
        }
    }

    private Reservation mockReserveProducts() {
        LOGGER.info("PHASE 3: ProductService.reserveProducts() would be called right here.");

        Reservation r = new Reservation(UUID.randomUUID());

        ReservationItem reservationItem = new ReservationItem("Dummy Product", 0.0,
                "Dummy Short", "Dummy Description", "DummyType");

        reservationItem.setProductId(UUID.randomUUID());
        reservationItem.setQuantity(1);

        r.setItems(List.of(reservationItem));
        return r;
    }

    private Transaction mockCreateTransaction() {
        LOGGER.info("PHASE 3: PaymentService.createTransaction() would be called here.");

        return new Transaction(UUID.randomUUID(), UUID.randomUUID(), "DUMMY");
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
        throw new WebApplicationException(detail, Response.status(status).entity(problem).build());
    }

    private boolean verifyThatUserIsLoggedIn() {
        return identity != null && !identity.isAnonymous() && identity.getPrincipal().getName() != null;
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
            throwProblem(Response.Status.UNAUTHORIZED, "Invalid Token", "Token subject is not a valid UUID");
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
}