package edu.hm.dako.ecommerce;

import edu.hm.dako.ApiException;
import edu.hm.dako.CheckoutServiceApi;
import edu.hm.dako.ecommerce.calculation.BasketPricingCalculator;
import edu.hm.dako.ecommerce.client.ApiClientsFactory;
import edu.hm.dako.ecommerce.messaging.BasketEventPublisher;
import edu.hm.dako.ecommerce.persistence.BasketEntity;
import edu.hm.dako.ecommerce.persistence.BasketMapper;
import edu.hm.dako.ecommerce.persistence.DBService;
import edu.hm.dako.ecommerce.security.SecurityValidator;
import edu.hm.dako.ecommerce.validation.ReservationSnapshotValidator;
import edu.hm.dako.model.Basket;
import edu.hm.dako.model.BasketItem;
import edu.hm.dako.payment.model.Transaction;
import edu.hm.dako.product.ProductServiceApi;
import edu.hm.dako.product.model.Reservation;
import edu.hm.dako.product.model.ReservationItem;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.PersistenceException;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Implements the REST endpoints defined in checkout-openapi.yaml.
 */
@ApplicationScoped
public class CheckoutService implements CheckoutServiceApi {

    private static final Logger LOGGER = Logger.getLogger(CheckoutService.class.getName());

    @Inject
    private BasketEventPublisher basketEventPublisher;

    @Inject
    private DBService dbService;

    @Inject
    private BasketMapper basketMapper;

    @Inject
    private SecurityValidator securityValidator;

    @Inject
    private ApiClientsFactory apiClientsFactory;

    @Inject
    private ReservationSnapshotValidator reservationSnapshotValidator;

    @Inject
    private BasketPricingCalculator basketPricingCalculator;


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

        final Map<UUID, ReservationItem> reservationIndex =
                buildReservationIndexOrFail(basket, reservation);

        final BigDecimal totalAmount = calculateTotalAmount(basket, reservationIndex);

        final Transaction transaction =
                performPaymentWithCompensation(userId, totalAmount, reservation);

        final BasketEntity basketEntity =
                persistBasket(basket, userId, reservation, reservationIndex, transaction, totalAmount);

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
            ProductServiceApi productServiceApi = apiClientsFactory.getProductServiceApi();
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
                    "Could not reserve product stock: " + securityValidator.safeBody(e),
                    e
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
            apiClientsFactory.getProductServiceApi().deleteReservation(reservationId);
            LOGGER.info("Reservation cancelled, reservationId=" + reservationId);
        } catch (ApiException e) {
            LOGGER.log(Level.WARNING,
                    "Could not cancel reservationId=" + reservationId + ": " + securityValidator.safeBody(e), e);
        }
    }

    /**
     * Validates basket vs. reservation snapshot and builds an index for mapping/pricing.
     *
     * @param basket      incoming basket payload
     * @param reservation reservation snapshot returned by Product Service
     * @return reservation items indexed by product id
     * @throws jakarta.ws.rs.WebApplicationException if validation fails
     */
    private Map<UUID, ReservationItem> buildReservationIndexOrFail(final Basket basket,
                                                                   final Reservation reservation) {
        try {
            return reservationSnapshotValidator.validateAndToIndex(basket, reservation);
        } catch (IllegalArgumentException e) {
            throw securityValidator.problem(
                    Response.Status.BAD_REQUEST,
                    "Invalid basket",
                    e.getMessage(), e
            );
        } catch (IllegalStateException e) {
            throw securityValidator.problem(
                    Response.Status.SERVICE_UNAVAILABLE,
                    "Invalid reservation snapshot",
                    e.getMessage(), e
            );
        }
    }

    /**
     * Calculates the total amount using the validated reservation index.
     *
     * @param basket           incoming basket payload
     * @param reservationIndex reservation items indexed by product id (validated)
     * @return total amount to be charged
     * @throws jakarta.ws.rs.WebApplicationException if pricing fails or total is invalid
     */
    private BigDecimal calculateTotalAmount(final Basket basket,
                                            final Map<UUID, ReservationItem> reservationIndex) {

        final double total;
        try {
            total = basketPricingCalculator.calculateTotal(basket, reservationIndex);
        } catch (IllegalStateException e) {
            throw securityValidator.problem(
                    Response.Status.SERVICE_UNAVAILABLE,
                    "Pricing data missing",
                    e.getMessage(), e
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
        return apiClientsFactory.getPaymentServiceApi().createTransaction(transaction);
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
                    "Payment was rejected: " + securityValidator.safeBody(e),
                    e
            );
        }
    }

    private void cancelPayment(final UUID transactionId) {
        if (transactionId == null) {
            return;
        }

        try {
            apiClientsFactory.getPaymentServiceApi().cancelTransaction(transactionId);
            LOGGER.info("Payment cancelled, transactionId=" + transactionId);
        } catch (ApiException e) {
            LOGGER.log(Level.WARNING,
                    "Could not cancel transactionId=" + transactionId + ": " + securityValidator.safeBody(e), e);
        }
    }

    /**
     * Builds and persists the BasketEntity.
     *
     * @param basket           incoming Basket from the client
     * @param userId           authenticated user's UUID
     * @param reservation      Reservation returned by the Product Service
     * @param reservationIndex reservation items indexed by product id (validated snapshot)
     * @param transaction      Transaction returned by the Payment Service
     * @param totalAmount      total amount of the basket
     * @return persisted BasketEntity
     */
    private BasketEntity persistBasket(final Basket basket,
                                       final UUID userId,
                                       final Reservation reservation,
                                       final Map<UUID, ReservationItem> reservationIndex,
                                       final Transaction transaction,
                                       final BigDecimal totalAmount) {

        final UUID reservationId = requireReservationId(reservation);
        final UUID transactionId = requireTransactionId(transaction);

        final BasketEntity entity = buildBasketEntity(
                basket, userId, reservationIndex, totalAmount, reservationId, transactionId
        );

        persistBasketEntity(entity, reservationId, transactionId);

        return entity;
    }

    /**
     * Ensures the reservation and its id are present.
     *
     * @param reservation reservation returned by the Product Service
     * @return reservation id
     * @throws jakarta.ws.rs.WebApplicationException if reservation or id is missing
     */
    private UUID requireReservationId(final Reservation reservation) {
        if (reservation == null) {
            throw securityValidator.problem(Response.Status.SERVICE_UNAVAILABLE,
                    "Invalid reservation response",
                    "Reservation must not be null");
        }
        final UUID reservationId = reservation.getReservationId();
        if (reservationId == null) {
            throw securityValidator.problem(Response.Status.SERVICE_UNAVAILABLE,
                    "Invalid reservation response",
                    "Product Service did not return a reservation_id");
        }
        return reservationId;
    }

    /**
     * Builds a BasketEntity from request data and reservation snapshot index.
     *
     * @param basket           incoming basket payload
     * @param userId           authenticated user id
     * @param reservationIndex reservation items indexed by product id (validated)
     * @param totalAmount      calculated total amount
     * @param reservationId    reservation id to store in the entity
     * @param transactionId    payment transaction id to store in the entity
     * @return fully populated BasketEntity
     * @throws jakarta.ws.rs.WebApplicationException if mapping fails
     */
    private BasketEntity buildBasketEntity(final Basket basket,
                                           final UUID userId,
                                           final Map<UUID, ReservationItem> reservationIndex,
                                           final BigDecimal totalAmount,
                                           final UUID reservationId,
                                           final UUID transactionId) {
        try {

            final BasketEntity entity = basketMapper.toBasketEntity(basket, userId, reservationIndex);
            entity.setReservationId(reservationId);
            entity.setPaymentId(transactionId);
            entity.setTotalPrice(totalAmount.doubleValue());
            return entity;

        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.WARNING, "Invalid basket payload while building basket entity", e);
            throw securityValidator.problem(Response.Status.BAD_REQUEST,
                    "Invalid basket",
                    e.getMessage(), e);

        } catch (IllegalStateException e) {
            cancelReservation(reservationId);
            cancelPayment(transactionId);

            LOGGER.log(Level.WARNING, "Invalid reservation snapshot while building basket entity", e);
            throw securityValidator.problem(Response.Status.SERVICE_UNAVAILABLE,
                    "Invalid reservation snapshot",
                    e.getMessage(), e);
        }
    }

    /**
     * Persists the basket entity in the database.
     *
     * @param entity        basket entity to persist
     * @param reservationId reservation id used for compensation on failure
     * @param transactionId transaction id used for compensation on failure
     * @throws jakarta.ws.rs.WebApplicationException if persistence fails
     */
    private void persistBasketEntity(final BasketEntity entity,
                                     final UUID reservationId,
                                     final UUID transactionId) {
        try {
            dbService.createBasket(entity);

        } catch (PersistenceException e) {
            cancelReservation(reservationId);
            cancelPayment(transactionId);

            LOGGER.log(Level.SEVERE, "Persisting basket failed", e);
            throw securityValidator.problem(Response.Status.SERVICE_UNAVAILABLE,
                    "Persistence failed",
                    "Could not store basket", e);
        }
    }

    /**
     * Ensures the transaction and its id are present.
     *
     * @param transaction transaction returned by the Payment Service
     * @return transaction id
     * @throws jakarta.ws.rs.WebApplicationException if transaction or id is missing
     */
    private UUID requireTransactionId(final Transaction transaction) {
        if (transaction == null) {
            throw securityValidator.problem(Response.Status.SERVICE_UNAVAILABLE,
                    "Invalid payment response",
                    "Transaction must not be null");
        }
        final UUID transactionId = transaction.getTransactionId();
        if (transactionId == null) {
            throw securityValidator.problem(Response.Status.SERVICE_UNAVAILABLE,
                    "Invalid payment response",
                    "Payment Service did not return a transaction_id");
        }
        return transactionId;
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
                    "Could not publish basket event", e
            );
        }
    }
}