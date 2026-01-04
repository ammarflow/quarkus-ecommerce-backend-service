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
import edu.hm.dako.model.Order;
import edu.hm.dako.payment.PaymentServiceApi;
import edu.hm.dako.payment.model.Transaction;
import edu.hm.dako.product.ProductServiceApi;
import edu.hm.dako.product.model.Reservation;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.PersistenceException;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.core.Response;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.Collectors;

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
     *
     * @param basket The shopping basket from the checkout service.
     */
    public void handleNewOrder(final Basket basket) {
        if (dbService.existsByBasketId(basket.getBasketId())) {
            LOGGER.info("Order for basket " + basket.getBasketId() + " already exists. Skipping.");
            return;
        }

        UUID localOrderId = UUID.randomUUID();
        String token;
        OrderEntity orderEntity;

        try {
            orderEntity = orderMapper.toEntity(basket, localOrderId);
            token = "Bearer " + keycloakOidcClient.createClientToken();
        } catch (IOException e) {
            LOGGER.severe("Authentication failed before processing: " + e.getMessage());
            throw new IllegalStateException("Auth Error", e);
        }

        try {
            Reservation updateStatus = new Reservation();
            updateStatus.setStatus("CONFIRMED");

            if (basket.getReservationId() != null) {
                getProductServiceApi(token).confirmReservation(
                        basket.getReservationId(),
                        updateStatus,
                        new HashMap<>()
                );
                LOGGER.info("Product reservation confirmed: " + basket.getReservationId());
            }
        } catch (ApiException e) {
            LOGGER.severe("Failed to confirm reservation. Aborting order. Error: " + e.getMessage());
            throw new IllegalStateException("Product Service failed", e);
        }

        try {
            if (basket.getPaymentId() != null) {
                Transaction updateRequest = new Transaction();
                updateRequest.setOrderId(orderEntity.getOrderId());

                getPaymentServiceApi(token).updateTransaction(basket.getPaymentId(), updateRequest);
                LOGGER.info("Payment transaction updated: " + basket.getPaymentId());
            }
        } catch (ApiException e) {
            LOGGER.severe("Payment update failed! Initiating rollback of product reservation...");
            compensateProductReservation(token, basket.getReservationId());

            throw new IllegalStateException("Payment Service failed, rolled back reservation", e);
        }

        try {
            dbService.createOrder(orderEntity);
            LOGGER.info("Order persisted successfully: " + orderEntity.getOrderId());
        } catch (PersistenceException e) {
            LOGGER.severe("Database save failed! Initiating full rollback (Payment + Reservation)...");

            if (basket.getPaymentId() != null) {
                try {
                    getPaymentServiceApi(token).cancelTransaction(basket.getPaymentId());
                    LOGGER.info("Rollback: Payment cancelled.");
                } catch (ApiException | ProcessingException ex) {
                    LOGGER.severe("CRITICAL: Failed to rollback Payment! Manual check required.");
                }
            }

            compensateProductReservation(token, basket.getReservationId());

            throw new IllegalStateException("Database save failed, order processing aborted.", e);
        }
    }

    /**
     * Helper method to rollback a confirmed reservation in case of subsequent errors.
     *
     * @param token         The service token used for authentication.
     * @param reservationId The ID of the reservation that needs to be deleted.
     */
    private void compensateProductReservation(final String token, final UUID reservationId) {
        if (reservationId == null) {
            return;
        }
        try {
            getProductServiceApi(token).deleteReservation(reservationId);
            LOGGER.info("Rollback successful: Reservation " + reservationId + " deleted.");
        } catch (ApiException ex) {
            LOGGER.severe("CRITICAL: Rollback failed for reservation " + reservationId + ". " + ex.getMessage());
        }
    }

    @Override
    public void cancelOrder(final UUID orderId, final String authorizationHeaderValue) {
        securityValidator.validateToken(authorizationHeaderValue);
        UUID userId = securityValidator.getUserId();

        OrderEntity entity = dbService.findOrderByOrderId(orderId);

        if (entity == null) {
            securityValidator.throwProblem(Response.Status.NOT_FOUND, "Not Found", "Order not found");
            return;
        }

        if (!entity.getUserId().equals(userId)) {
            securityValidator.throwProblem(Response.Status.FORBIDDEN, "Forbidden", "Not your order");
            return;
        }

        try {
            String serviceToken = "Bearer " + keycloakOidcClient.createClientToken();

            if (entity.getReservationId() != null) {
                try {
                    getProductServiceApi(serviceToken).deleteReservation(entity.getReservationId());
                } catch (ApiException e) {
                    LOGGER.warning("Could not delete reservation: " + e.getMessage());
                }
            }

            if (entity.getPaymentId() != null) {
                getPaymentServiceApi(serviceToken).cancelTransaction(entity.getPaymentId());
            }

            dbService.deleteOrder(entity);
            LOGGER.info("Order deleted successfully.");

        } catch (IOException e) {
            LOGGER.severe("Keycloak Auth failed: " + e.getMessage());
            securityValidator.throwProblem(Response.Status.INTERNAL_SERVER_ERROR, "Internal Error", "Auth failed");
        } catch (ApiException e) {
            LOGGER.severe("Failed to cancel payment via API: " + e.getResponseBody());
            securityValidator.throwProblem(Response.Status.BAD_GATEWAY, "Cancel Failed", "Upstream service failed");
        }
    }

    @Override
    public GetOrders200Response getOrders(final String authorizationHeaderValue) {
        securityValidator.validateToken(authorizationHeaderValue);
        UUID userId = securityValidator.getUserId();

        List<OrderEntity> entities = dbService.findOrdersByUserId(userId);
        List<Order> orders = entities.stream()
                .map(orderMapper::toOrder)
                .collect(Collectors.toList());

        GetOrders200Response response = new GetOrders200Response();
        response.setOrders(orders);
        return response;
    }

    private ProductServiceApi getProductServiceApi(final String authorizationHeaderValue) {
        String productServiceBasePath = "http://localhost:8082";
        ApiClient apiClient = getApiClient(productServiceBasePath, authorizationHeaderValue);
        return new ProductServiceApi(apiClient);
    }

    private PaymentServiceApi getPaymentServiceApi(final String authorizationHeaderValue) {
        String paymentServiceBasePath = "http://localhost:8081";
        ApiClient apiClient = getApiClient(paymentServiceBasePath, authorizationHeaderValue);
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