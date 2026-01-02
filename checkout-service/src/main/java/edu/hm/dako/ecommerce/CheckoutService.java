package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.core.JsonProcessingException;
import edu.hm.dako.ApiClient;
import edu.hm.dako.ApiException;
import edu.hm.dako.CheckoutServiceApi;
import edu.hm.dako.ecommerce.keycloak.KeycloakOidcClient;
import edu.hm.dako.ecommerce.messaging.KafkaService;
import edu.hm.dako.ecommerce.persistence.BasketEntity;
import edu.hm.dako.ecommerce.persistence.BasketMapper;
import edu.hm.dako.ecommerce.persistence.DBService;
import edu.hm.dako.ecommerce.security.SecurityValidator;
import edu.hm.dako.model.Basket;
import edu.hm.dako.model.BasketEvent;
import edu.hm.dako.model.BasketItem;
import edu.hm.dako.payment.PaymentServiceApi;
import edu.hm.dako.payment.model.Transaction;
import edu.hm.dako.product.ProductServiceApi;
import edu.hm.dako.product.model.Reservation;
import edu.hm.dako.product.model.ReservationItem;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.PersistenceException;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.io.IOException;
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

    @ConfigProperty(name = "checkout.payment-service.base-url")
    private String paymentServiceBaseUrl;

    @ConfigProperty(name = "checkout.product-service.base-url")
    private String productServiceBaseUrl;

    @Inject
    private KeycloakOidcClient keycloakOidcClient;

    @Inject
    private KafkaService kafkaService;

    @Inject
    private DBService dbService;

    @Inject
    private BasketMapper basketMapper;

    @Inject
    private SecurityValidator securityValidator;

    /**
     * Creates and persists a new basket for the authenticated user.
     *
     * @param basket                   incoming Basket from request
     * @param authorizationHeaderValue Authorization header (Bearer token)
     * @return stored basket including reservation_id and payment_id
     */
    @Override
    @Transactional
    public Basket initializeBasket(final Basket basket, final String authorizationHeaderValue) {
        LOGGER.info("Received initializeBasket call");

        securityValidator.validateToken(authorizationHeaderValue);
        validateBasket(basket);

        final UUID userId = securityValidator.getUserId();

        final Reservation reservation = reserveProductStock(basket);

        final double totalAmount = round(calculateTotalAmount(basket, reservation));

        final Transaction transaction = performPaymentWithCompensation(userId, totalAmount, reservation);

        final BasketEntity basketEntity = persistBasket(basket, userId, reservation, transaction, totalAmount);

        final Basket result = basketMapper.toBasket(basketEntity);
        sendMessage(result);

        LOGGER.info("Basket created, basketId=" + result.getBasketId()
                + ", totalAmount=" + totalAmount);

        return result;
    }

    /**
     * Retrieves a basket for the Order Service.
     *
     * @param basketId                 basket id
     * @param authorizationHeaderValue Authorization header (Bearer token)
     * @return stored basket for the given basket-id
     */
    @Override
    @Transactional(Transactional.TxType.SUPPORTS)
    public Basket getBasket(final UUID basketId, final String authorizationHeaderValue) {
        LOGGER.info("Received getBasket call, basketId=" + basketId);

        securityValidator.validateToken(authorizationHeaderValue);

        if (!securityValidator.verifyOrderServiceRole()) {
            securityValidator.throwProblem(
                    Response.Status.FORBIDDEN,
                    "Forbidden",
                    "Only the Order Service is allowed to access this basket"
            );
        }

        BasketEntity basketEntity = dbService.getBasket(basketId);
        if (basketEntity == null) {
            securityValidator.throwProblem(
                    Response.Status.NOT_FOUND,
                    "Not Found",
                    "Basket not found for ID: " + basketId
            );
            return null;
        }

        LOGGER.info("Basket found for id=" + basketId);

        return basketMapper.toBasket(basketEntity);
    }

    /**
     * Validates structure of an incoming basket payload.
     *
     * @param basket basket to validate
     */
    private void validateBasket(final Basket basket) {
        if (basket == null) {
            securityValidator.throwProblem(
                    Response.Status.BAD_REQUEST,
                    "Invalid basket",
                    "Basket payload must not be null"
            );
            return;
        }

        final List<BasketItem> items = basket.getBasketItems();
        validateBasketItemsNotEmpty(items);

        for (BasketItem item : items) {
            validateBasketItem(item);
        }
    }

    private void validateBasketItemsNotEmpty(final List<BasketItem> items) {
        if (items == null || items.isEmpty()) {
            securityValidator.throwProblem(
                    Response.Status.BAD_REQUEST,
                    "Invalid basket",
                    "basket_items must not be empty"
            );
        }
    }

    private void validateBasketItem(final BasketItem item) {
        if (item == null) {
            securityValidator.throwProblem(
                    Response.Status.BAD_REQUEST,
                    "Invalid basket",
                    "basket_items must not contain null entries"
            );
            return;
        }

        if (item.getAmount() == null || item.getAmount() <= 0) {
            securityValidator.throwProblem(
                    Response.Status.BAD_REQUEST,
                    "Invalid basket",
                    "amount must be >= 1"
            );
            return;
        }

        if (item.getProduct() == null || item.getProduct().getProductId() == null) {
            securityValidator.throwProblem(
                    Response.Status.BAD_REQUEST,
                    "Invalid basket",
                    "product.product_id must be set"
            );
        }
    }

    /**
     * Builds a reservation object and calls Product Service.
     *
     * @param basket            incoming basket
     * @param productServiceApi configured product client
     * @return reservation response from the Product Service
     * @throws ApiException on upstream errors
     */
    private Reservation createReservation(final Basket basket,
                                          final ProductServiceApi productServiceApi) throws ApiException {

        Reservation reservation = new Reservation();

        for (BasketItem basketItem : basket.getBasketItems()) {
            ReservationItem reservationItem = new ReservationItem();
            reservationItem.setProductId(basketItem.getProduct().getProductId());
            reservationItem.setQuantity(basketItem.getAmount());
            reservation.addItemsItem(reservationItem);
        }

        return productServiceApi.reserveProducts(reservation);
    }

    /**
     * Builds a reservation and calls Product Service with proper error mapping.
     *
     * @param basket incoming Basket from the checkout request
     * @return Reservation returned by the Product Service
     */
    private Reservation reserveProductStock(final Basket basket) {

        try {
            ProductServiceApi productServiceApi = getProductServiceApi();
            Reservation reservation = createReservation(basket, productServiceApi);

            if (reservation == null || reservation.getReservationId() == null) {
                securityValidator.throwProblem(
                        Response.Status.SERVICE_UNAVAILABLE,
                        "Invalid reservation response",
                        "Product Service did not return a reservation_id"
                );
                return null;
            }

            return reservation;

        } catch (ApiException e) {
            securityValidator.logUpstreamError("ProductService.reserveProducts", e);
            securityValidator.throwProblem(
                    securityValidator.mapUpstreamToCheckoutStatus(e),
                    "Product reservation failed",
                    "Could not reserve product stock: " + securityValidator.safeBody(e)
            );
            return null;
        }
    }

    /**
     * Cancels a product reservation in the Product Service.
     *
     * <p>This method must not hide the original checkout error. Any cancellation failure is logged only.</p>
     *
     * @param reservationId reservation id to cancel
     */
    private void cancelReservation(final UUID reservationId) {
        if (reservationId == null) {
            return;
        }

        try {
            getProductServiceApi().deleteReservation(reservationId);
            LOGGER.info("Reservation cancelled, reservationId=" + reservationId);
        } catch (ApiException e) {
            LOGGER.log(Level.WARNING,
                    "Could not cancel reservationId=" + reservationId + ": " + securityValidator.safeBody(e), e);
        }
    }

    private double round(final double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    /**
     * Validates the reservation snapshot and calculates the total amount.
     *
     * @param basket      incoming Basket from the client
     * @param reservation Reservation returned by the Product Service
     * @return total amount to be charged for this basket
     */
    private double calculateTotalAmount(final Basket basket, final Reservation reservation) {

        try {
            basketMapper.validateReservationSnapshot(basket, reservation);
        } catch (IllegalStateException e) {
            securityValidator.throwProblem(
                    Response.Status.SERVICE_UNAVAILABLE,
                    "Invalid reservation snapshot",
                    e.getMessage()
            );
            return 0.0;
        }

        final double totalAmount;
        try {
            totalAmount = basketMapper.calculateTotalAmountFromReservation(basket, reservation);
        } catch (IllegalStateException e) {
            securityValidator.throwProblem(
                    Response.Status.SERVICE_UNAVAILABLE,
                    "Pricing data missing",
                    e.getMessage()
            );
            return 0.0;
        }

        if (totalAmount <= 0) {
            securityValidator.throwProblem(
                    Response.Status.CONFLICT,
                    "Invalid total",
                    "Total amount must be > 0"
            );
            return 0.0;
        }

        return totalAmount;
    }

    /**
     * Calls the Payment Service to create a transaction.
     *
     * @param userId      authenticated user id (from JWT)
     * @param totalAmount amount to be charged
     * @return created Transaction from the Payment Service
     */
    private Transaction performPayment(final UUID userId,
                                       final double totalAmount) throws ApiException {

        Transaction transaction = new Transaction();
        transaction.setUserId(userId);
        transaction.setAmount(totalAmount);
        return getPaymentServiceApi().createTransaction(transaction);
    }

    /**
     * Creates a transaction in the Payment Service and compensates by cancelling the product reservation
     * if the payment request fails.
     *
     * @param userId      authenticated user id (from JWT)
     * @param totalAmount amount to be charged
     * @param reservation reservation returned by the Product Service (used for compensation)
     * @return created Transaction from the Payment Service
     */
    private Transaction performPaymentWithCompensation(final UUID userId,
                                                       final double totalAmount,
                                                       final Reservation reservation) {
        try {
            return performPayment(userId, totalAmount);
        } catch (ApiException e) {
            cancelReservation(reservation != null ? reservation.getReservationId() : null);

            securityValidator.logUpstreamError("PaymentService.createTransaction", e);
            securityValidator.throwProblem(
                    securityValidator.mapUpstreamToCheckoutStatus(e),
                    "Payment failed",
                    "Payment was rejected: " + securityValidator.safeBody(e)
            );
            return null;
        }
    }

    /**
     * Builds and persists the BasketEntity.
     *
     * @param basket      incoming Basket from the client
     * @param userId      authenticated user's UUID
     * @param reservation Reservation returned by the Product Service
     * @param transaction Transaction returned by the Payment Service
     * @param totalAmount total amount of the basket
     * @return persisted BasketEntity
     */
    private BasketEntity persistBasket(final Basket basket,
                                       final UUID userId,
                                       final Reservation reservation,
                                       final Transaction transaction,
                                       final double totalAmount) {

        if (transaction == null || transaction.getTransactionId() == null) {
            securityValidator.throwProblem(
                    Response.Status.SERVICE_UNAVAILABLE,
                    "Invalid payment response",
                    "Payment Service did not return a transaction_id"
            );
            return null;
        }

        try {
            BasketEntity entity = basketMapper.toBasketEntity(basket, userId, reservation);
            entity.setReservationId(reservation.getReservationId());
            entity.setPaymentId(transaction.getTransactionId());
            entity.setTotalPrice(totalAmount);

            dbService.createBasket(entity);
            return entity;

        } catch (PersistenceException e) {
            cancelReservation(reservation != null ? reservation.getReservationId() : null);

            // Payment kompensieren, falls möglich
            // cancelPayment(transaction != null ? transaction.getTransactionId() : null);

            LOGGER.log(Level.SEVERE, "Persisting basket failed", e);
            securityValidator.throwProblem(
                    Response.Status.SERVICE_UNAVAILABLE,
                    "Persistence failed",
                    "Could not store basket"
            );
            return null;
        }
    }

    /**
     * Publishes a basket-created event.
     *
     * @param basket created basket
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
     * Creates a client for the Payment Service.
     *
     * @return PaymentServiceApi client using a service token
     */
    private PaymentServiceApi getPaymentServiceApi() {
        ApiClient apiClient = getApiClient(paymentServiceBaseUrl);
        return new PaymentServiceApi(apiClient);
    }

    /**
     * Creates a client for the Product Service.
     *
     * @return ProductServiceApi client using a service token
     */
    private ProductServiceApi getProductServiceApi() {
        ApiClient apiClient = getApiClient(productServiceBaseUrl);
        return new ProductServiceApi(apiClient);
    }

    /**
     * Creates an ApiClient for a downstream service, using a service token.
     *
     * @param basePath base URL of the target service
     * @return configured ApiClient instance
     */
    private ApiClient getApiClient(final String basePath) {
        ApiClient apiClient = new ApiClient();
        apiClient.setBasePath(basePath);

        String serviceToken = getServiceToken();
        if (serviceToken != null) {
            apiClient.addDefaultHeader("Authorization", serviceToken);
        }

        return apiClient;
    }

    /**
     * Creates a service access token using the client credentials grant.
     *
     * @return the Authorization header value in the form "Bearer {@code token}"
     */
    private String getServiceToken() {
        try {
            return "Bearer " + keycloakOidcClient.getClientToken();
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed to obtain client token from Keycloak", e);
            securityValidator.throwProblem(
                    Response.Status.INTERNAL_SERVER_ERROR,
                    "Service authentication failed",
                    "Could not obtain client token from Keycloak"
            );

            return null;
        }
    }
}