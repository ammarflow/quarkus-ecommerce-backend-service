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
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Service implementation for managing e-commerce orders.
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
     * Uses the Service-Account to communicate with upstream services.
     *
     * @param basket The shopping basket from the checkout service.
     */
    public void handleNewOrder(final Basket basket) {
        if (dbService.existsByBasketId(basket.getBasketId())) {
            return;
        }

        UUID localOrderId = UUID.randomUUID();

        try {
            OrderEntity orderEntity = orderMapper.toEntity(basket, localOrderId);
            String token = "Bearer " + keycloakOidcClient.createClientToken();
            LOGGER.info("SERVICE TOKEN (debug): " + token);

            Reservation updateStatus = new Reservation();
            updateStatus.setStatus("CONFIRMED");

            if (basket.getReservationId() != null) {
                getProductServiceApi(token).confirmReservation(
                        basket.getReservationId(),
                        updateStatus,
                        new HashMap<>()
                );
            }

            if (basket.getPaymentId() != null) {
                Transaction updateRequest = new Transaction();
                updateRequest.setOrderId(orderEntity.getOrderId());

                getPaymentServiceApi(token).updateTransaction(basket.getPaymentId(), updateRequest);
            }

            dbService.createOrder(orderEntity);
            LOGGER.info("Successfully created order with business ID: " + orderEntity.getOrderId());

        } catch (IOException e) {
            LOGGER.severe("Authentication with Keycloak failed: " + e.getMessage());
            throw new IllegalStateException("Internal Auth Error", e);
        } catch (ApiException e) {
            LOGGER.severe("API Error during order creation: " + e.getResponseBody());
            throw new IllegalStateException("Upstream Service Failed: " + e.getMessage(), e);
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
            String serviceTokenRaw = keycloakOidcClient.createClientToken();
            String serviceToken = "Bearer " + serviceTokenRaw;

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

    /**
     * Creates a ProductServiceApi client.
     *
     * @param authorizationHeaderValue Authorization header
     * @return product client
     */
    private ProductServiceApi getProductServiceApi(final String authorizationHeaderValue) {
        String productServiceBasePath = "http://localhost:8082";
        ApiClient apiClient = getApiClient(productServiceBasePath, authorizationHeaderValue);
        return new ProductServiceApi(apiClient);
    }

    /**
     * Creates a PaymentServiceApi client.
     *
     * @param authorizationHeaderValue Authorization header
     * @return payment client
     */
    private PaymentServiceApi getPaymentServiceApi(final String authorizationHeaderValue) {
        String paymentServiceBasePath = "http://localhost:8081";
        ApiClient apiClient = getApiClient(paymentServiceBasePath, authorizationHeaderValue);
        return new PaymentServiceApi(apiClient);
    }

    /**
     * Configures an ApiClient with base path and Authorization header.
     *
     * @param basePath                 service base URL
     * @param authorizationHeaderValue Authorization header
     * @return configured ApiClient
     */
    private ApiClient getApiClient(final String basePath, final String authorizationHeaderValue) {
        ApiClient apiClient = new ApiClient();
        if (authorizationHeaderValue != null) {
            apiClient.addDefaultHeader("Authorization", authorizationHeaderValue);
        }
        apiClient.setBasePath(basePath);
        return apiClient;
    }
}