package edu.hm.dako.ecommerce;

import edu.hm.dako.ApiClient;
import edu.hm.dako.ApiException;
import edu.hm.dako.OrderServiceApi;
import edu.hm.dako.checkout.model.Basket;
import edu.hm.dako.ecommerce.keycloak.KeycloakOidcClient;
import edu.hm.dako.ecommerce.persistence.DBService;
import edu.hm.dako.ecommerce.persistence.OrderEntity;
import edu.hm.dako.ecommerce.persistence.OrderMapper;
import edu.hm.dako.ecommerce.security.SecurityValidator;
import edu.hm.dako.model.GetOrders200Response;
import edu.hm.dako.payment.PaymentServiceApi;
import edu.hm.dako.payment.model.Transaction;
import edu.hm.dako.product.ProductServiceApi;
import edu.hm.dako.product.model.Reservation;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.PersistenceException;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

import java.io.IOException;
import java.util.HashMap;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Service implementation for managing e-commerce orders.
 * Implements the Saga pattern (Orchestration) to handle distributed transactions with compensation.
 */
@ApplicationScoped
@Transactional
public class OrderService implements OrderServiceApi {

    private static final Logger LOGGER = Logger.getLogger(OrderService.class.getName());

    @Inject
    private DBService dbService;

    @Inject
    private OrderMapper orderMapper;

    @Inject
    private KeycloakOidcClient keycloakOidcClient;

    @Inject
    private SecurityValidator securityValidator;

    /**
     * Handles the creation of a new order from a validated basket.
     * Includes Idempotency Check and Saga Compensation logic.
     * If any step (Product Reservation, Payment, Database Save) fails,
     * the system initiates a compensation sequence to rollback changes in external services.
     *
     * @param basket The shopping basket from the checkout service.
     * @throws WebApplicationException if the order processing fails at any stage.
     */
    public void handleNewOrder(final Basket basket) {
        if (dbService.existsByBasketId(basket.getBasketId())) {
            LOGGER.info("Order for basket " + basket.getBasketId() + " already exists. Skipping.");
            return;
        }

        final UUID localOrderId = UUID.randomUUID();
        final OrderEntity orderEntity = orderMapper.toEntity(basket, localOrderId);
        String token;

        try {
            token = "Bearer " + keycloakOidcClient.createClientToken();

            confirmReservation(token, basket.getReservationId());
            LOGGER.info("Product reservation confirmed: " + basket.getReservationId());

            updateTransaction(token, basket.getPaymentId(), localOrderId);
            LOGGER.info("Payment transaction updated: " + basket.getPaymentId());

            dbService.createOrder(orderEntity);
            LOGGER.info("Order persisted successfully: " + orderEntity.getOrderId());

        } catch (IOException | ApiException | PersistenceException | ProcessingException e) {
            LOGGER.log(Level.SEVERE, "Saga failed! Initiating Compensation. Reason: " + e.getMessage(), e);

            try {
                String rollbackToken = "Bearer " + keycloakOidcClient.createClientToken();
                cleanupExternalServices(rollbackToken, basket.getReservationId(), basket.getPaymentId());
            } catch (IOException ex) {
                LOGGER.severe("CRITICAL: Could not get token for rollback! Data inconsistency possible.");
            }

            throw new WebApplicationException("Order processing failed", e, Response.Status.BAD_GATEWAY);
        }
    }

    /**
     * Cancels an existing order.
     * Triggers compensation in Payment and Product services before deleting the local order.
     *
     * @param orderId                  The UUID of the order to cancel.
     * @param authorizationHeaderValue The JWT token of the calling user.
     */
    @Override
    public void cancelOrder(final UUID orderId, final String authorizationHeaderValue) {
        securityValidator.validateToken(authorizationHeaderValue);

        OrderEntity entity = dbService.findOrderByOrderId(orderId);
        if (entity == null) {
            securityValidator.throwProblem(Response.Status.NOT_FOUND, "Not Found", "Order not found");
            return;
        }

        if (!entity.getUserId().equals(securityValidator.getUserId())) {
            securityValidator.throwProblem(Response.Status.FORBIDDEN, "Forbidden", "Not your order");
            return;
        }

        try {
            String serviceToken = "Bearer " + keycloakOidcClient.createClientToken();

            cleanupExternalServices(serviceToken, entity.getReservationId(), entity.getPaymentId());

            dbService.deleteOrder(entity);
            LOGGER.info("Order deleted successfully.");

        } catch (IOException e) {
            LOGGER.severe("Keycloak Auth failed during cancel: " + e.getMessage());
            throw new WebApplicationException("Internal Error: Auth failed", Response.Status.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Retrieves all orders for the authenticated user.
     *
     * @param authorizationHeaderValue The JWT token of the calling user.
     * @return A list of orders belonging to the user.
     */
    @Override
    public GetOrders200Response getOrders(final String authorizationHeaderValue) {
        securityValidator.validateToken(authorizationHeaderValue);

        GetOrders200Response response = new GetOrders200Response();
        response.setOrders(dbService.findOrdersByUserId(securityValidator.getUserId()).stream()
                .map(orderMapper::toOrder)
                .toList());
        return response;
    }

    /**
     * Confirms the product reservation in the Product Service.
     *
     * @param token         The service-to-service authentication token.
     * @param reservationId The UUID of the reservation to confirm.
     * @throws ApiException if the Product Service returns an error.
     */
    private void confirmReservation(final String token, final UUID reservationId) throws ApiException {
        if (reservationId != null) {
            Reservation updateStatus = new Reservation();
            updateStatus.setStatus("CONFIRMED");
            getProductServiceApi(token).confirmReservation(reservationId, updateStatus, new HashMap<>());
        }
    }

    /**
     * Updates the transaction in the Payment Service with the Order ID.
     *
     * @param token     The service-to-service authentication token.
     * @param paymentId The UUID of the payment transaction.
     * @param orderId   The UUID of the created order.
     * @throws ApiException if the Payment Service returns an error.
     */
    private void updateTransaction(final String token, final UUID paymentId, final UUID orderId) throws ApiException {
        if (paymentId != null) {
            Transaction updateRequest = new Transaction();
            updateRequest.setOrderId(orderId);
            getPaymentServiceApi(token).updateTransaction(paymentId, updateRequest);
        }
    }

    /**
     * Compensates (rolls back) actions on external services.
     * Used both in Saga error handling and Order Cancellation.
     *
     * @param token         The service-to-service authentication token.
     * @param reservationId The UUID of the reservation to delete (can be null).
     * @param paymentId     The UUID of the transaction to cancel (can be null).
     */
    private void cleanupExternalServices(final String token, final UUID reservationId, final UUID paymentId) {
        if (reservationId != null) {
            try {
                getProductServiceApi(token).deleteReservation(reservationId);
                LOGGER.info("Rollback: Reservation " + reservationId + " deleted.");
            } catch (ApiException e) {
                LOGGER.severe("CRITICAL: Failed to rollback reservation " + reservationId + ": " + e.getMessage());
            }
        }
        if (paymentId != null) {
            try {
                getPaymentServiceApi(token).cancelTransaction(paymentId);
                LOGGER.info("Rollback: Transaction " + paymentId + " cancelled.");
            } catch (ApiException e) {
                LOGGER.warning("Failed to cancel transaction (might not be processed yet): " + e.getMessage());
            }
        }
    }

    private ProductServiceApi getProductServiceApi(final String authorizationHeaderValue) {
        ApiClient apiClient = getApiClient("http://localhost:8082", authorizationHeaderValue);
        return new ProductServiceApi(apiClient);
    }

    private PaymentServiceApi getPaymentServiceApi(final String authorizationHeaderValue) {
        ApiClient apiClient = getApiClient("http://localhost:8081", authorizationHeaderValue);
        return new PaymentServiceApi(apiClient);
    }

    private ApiClient getApiClient(final String basePath, final String authorizationHeaderValue) {
        ApiClient apiClient = new ApiClient();
        if (authorizationHeaderValue != null) {
            apiClient.addDefaultHeader("Authorization", authorizationHeaderValue);
        }
        apiClient.setBasePath(basePath);
        return apiClient;
    }
}