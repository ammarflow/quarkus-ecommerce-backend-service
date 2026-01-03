package edu.hm.dako.ecommerce;

import edu.hm.dako.ApiClient;
import edu.hm.dako.ApiException;
import edu.hm.dako.CheckoutServiceApi;
import edu.hm.dako.ecommerce.keycloak.KeycloakOidcClient;
import edu.hm.dako.ecommerce.messaging.BasketEventPublisher;
import edu.hm.dako.ecommerce.persistence.BasketEntity;
import edu.hm.dako.ecommerce.persistence.BasketMapper;
import edu.hm.dako.ecommerce.persistence.DBService;
import edu.hm.dako.ecommerce.security.SecurityValidator;
import edu.hm.dako.model.Basket;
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
import java.math.BigDecimal;
import java.math.RoundingMode;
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
    private BasketEventPublisher basketEventPublisher;

    @Inject
    private KeycloakOidcClient keycloakOidcClient;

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
        final BigDecimal totalAmount = calculateTotalAmount(basket, reservation);

        final Transaction transaction = performPaymentWithCompensation(userId, totalAmount, reservation);

        final BasketEntity basketEntity =
                persistBasket(basket, userId, reservation, transaction, totalAmount);

        final Basket result = basketMapper.toBasket(basketEntity);

        publishBasketEventOrCompensate(
                result.getBasketId(),
                basketEntity.getReservationId(),
                basketEntity.getPaymentId()
        );

        LOGGER.info("Basket created, basketId=" + result.getBasketId()
                + ", totalAmount=" + totalAmount.toPlainString());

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
        securityValidator.requireOrderServiceRole();

        BasketEntity basketEntity = dbService.getBasket(basketId);
        if (basketEntity == null) {
            throw securityValidator.problem(
                    Response.Status.NOT_FOUND,
                    "Not Found",
                    "Basket not found for ID: " + basketId
            );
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
            throw securityValidator.problem(
                    Response.Status.BAD_REQUEST,
                    "Invalid basket",
                    "Basket payload must not be null"
            );
        }

        final List<BasketItem> items = basket.getBasketItems();
        validateBasketItemsNotEmpty(items);

        for (BasketItem item : items) {
            validateBasketItem(item);
        }
    }

    private void validateBasketItemsNotEmpty(final List<BasketItem> items) {
        if (items == null || items.isEmpty()) {
            throw securityValidator.problem(
                    Response.Status.BAD_REQUEST,
                    "Invalid basket",
                    "basket_items must not be empty"
            );
        }
    }

    private void validateBasketItem(final BasketItem item) {
        if (item == null) {
            throw securityValidator.problem(
                    Response.Status.BAD_REQUEST,
                    "Invalid basket",
                    "basket_items must not contain null entries"
            );
        }

        if (item.getAmount() == null || item.getAmount() <= 0) {
            throw securityValidator.problem(
                    Response.Status.BAD_REQUEST,
                    "Invalid basket",
                    "amount must be >= 1"
            );
        }

        if (item.getProduct() == null || item.getProduct().getProductId() == null) {
            throw securityValidator.problem(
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
                throw securityValidator.problem(
                        Response.Status.SERVICE_UNAVAILABLE,
                        "Invalid reservation response",
                        "Product Service did not return a reservation_id"
                );
            }

            return reservation;

        } catch (ApiException e) {
            securityValidator.logUpstreamError("ProductService.reserveProducts", e);
            throw securityValidator.problem(
                    securityValidator.mapUpstreamToCheckoutStatus(e),
                    "Product reservation failed",
                    "Could not reserve product stock: " + securityValidator.safeBody(e)
            );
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

    /**
     * Validates the reservation snapshot and calculates the total amount.
     *
     * @param basket      incoming Basket from the client
     * @param reservation Reservation returned by the Product Service
     * @return total amount to be charged for this basket
     */
    private BigDecimal calculateTotalAmount(final Basket basket, final Reservation reservation) {

        try {
            basketMapper.validateReservationSnapshot(basket, reservation);
        } catch (IllegalStateException e) {
            throw securityValidator.problem(
                    Response.Status.SERVICE_UNAVAILABLE,
                    "Invalid reservation snapshot",
                    e.getMessage()
            );
        }

        final double total;
        try {
            total = basketMapper.calculateTotalAmountFromReservation(basket, reservation);
        } catch (IllegalStateException e) {
            throw securityValidator.problem(
                    Response.Status.SERVICE_UNAVAILABLE,
                    "Pricing data missing",
                    e.getMessage()
            );
        }

        if (total <= 0) {
            throw securityValidator.problem(
                    Response.Status.CONFLICT,
                    "Invalid total",
                    "Total amount must be > 0"
            );
        }

        return BigDecimal.valueOf(total).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Calls the Payment Service to create a transaction.
     *
     * @param userId      authenticated user id (from JWT)
     * @param totalAmount amount to be charged
     * @return created Transaction from the Payment Service
     */
    private Transaction performPayment(final UUID userId,
                                       final BigDecimal totalAmount) throws ApiException {

        Transaction transaction = new Transaction();
        transaction.setUserId(userId);
        transaction.setAmount(totalAmount.doubleValue());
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
                                                       final BigDecimal totalAmount,
                                                       final Reservation reservation) {
        try {
            return performPayment(userId, totalAmount);
        } catch (ApiException e) {
            cancelReservation(reservation != null ? reservation.getReservationId() : null);

            securityValidator.logUpstreamError("PaymentService.createTransaction", e);
            throw securityValidator.problem(
                    securityValidator.mapUpstreamToCheckoutStatus(e),
                    "Payment failed",
                    "Payment was rejected: " + securityValidator.safeBody(e)
            );
        }
    }

    private void cancelPayment(final UUID transactionId) {
        if (transactionId == null) {
            return;
        }

        try {
            getPaymentServiceApi().cancelTransaction(transactionId);
            LOGGER.info("Payment cancelled, transactionId=" + transactionId);
        } catch (ApiException e) {
            LOGGER.log(Level.WARNING,
                    "Could not cancel transactionId=" + transactionId + ": " + securityValidator.safeBody(e), e);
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
                                       final BigDecimal totalAmount) {

        if (reservation == null || reservation.getReservationId() == null) {
            throw securityValidator.problem(
                    Response.Status.SERVICE_UNAVAILABLE,
                    "Invalid reservation response",
                    "Product Service did not return a reservation_id"
            );
        }

        if (transaction == null || transaction.getTransactionId() == null) {
            throw securityValidator.problem(
                    Response.Status.SERVICE_UNAVAILABLE,
                    "Invalid payment response",
                    "Payment Service did not return a transaction_id"
            );
        }

        final UUID reservationId = reservation.getReservationId();
        final UUID transactionId = transaction.getTransactionId();

        try {
            BasketEntity entity = basketMapper.toBasketEntity(basket, userId, reservation);
            entity.setReservationId(reservationId);
            entity.setPaymentId(transactionId);
            entity.setTotalPrice(totalAmount.doubleValue());

            dbService.createBasket(entity);
            return entity;

        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.WARNING, "Invalid basket payload while persisting basket", e);
            throw securityValidator.problem(
                    Response.Status.BAD_REQUEST,
                    "Invalid basket",
                    e.getMessage()
            );

        } catch (IllegalStateException e) {
            cancelReservation(reservationId);
            cancelPayment(transactionId);

            LOGGER.log(Level.WARNING, "Invalid reservation snapshot while persisting basket", e);
            throw securityValidator.problem(
                    Response.Status.SERVICE_UNAVAILABLE,
                    "Invalid reservation snapshot",
                    e.getMessage()
            );

        } catch (PersistenceException e) {
            cancelReservation(reservationId);
            cancelPayment(transactionId);

            LOGGER.log(Level.SEVERE, "Persisting basket failed", e);
            throw securityValidator.problem(
                    Response.Status.SERVICE_UNAVAILABLE,
                    "Persistence failed",
                    "Could not store basket"
            );
        }
    }

    /**
     * Publishes a basket event to the messaging system.
     *
     * <p>If publishing fails, this method compensates by cancelling the product reservation
     * and the payment to keep the checkout process consistent.</p>
     *
     * @param basketId      the basket identifier to publish (must not be {@code null})
     * @param reservationId the reservation identifier to cancel on failure (perhaps {@code null})
     * @param paymentId     the payment transaction identifier to cancel on failure (perhaps {@code null})
     * @throws jakarta.ws.rs.WebApplicationException if {@code basketId} is {@code null} or if publishing fails
     */
    private void publishBasketEventOrCompensate(final UUID basketId,
                                                final UUID reservationId,
                                                final UUID paymentId) {
        if (basketId == null) {
            throw securityValidator.problem(
                    Response.Status.SERVICE_UNAVAILABLE,
                    "Invalid basket",
                    "basket_id must not be null"
            );
        }

        try {
            basketEventPublisher.publishBasketEvent(basketId);
        } catch (IllegalStateException e) {
            cancelReservation(reservationId);
            cancelPayment(paymentId);

            LOGGER.log(Level.WARNING, "Event publishing failed, compensated reservation/payment", e);

            throw securityValidator.problem(
                    Response.Status.SERVICE_UNAVAILABLE,
                    "Event publishing failed",
                    "Could not publish basket event"
            );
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
        apiClient.addDefaultHeader("Authorization", serviceToken);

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
            throw securityValidator.problem(
                    Response.Status.INTERNAL_SERVER_ERROR,
                    "Service authentication failed",
                    "Could not obtain client token from Keycloak"
            );
        }
    }
}