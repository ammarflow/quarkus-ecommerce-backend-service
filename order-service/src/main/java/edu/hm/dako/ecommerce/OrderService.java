package edu.hm.dako.ecommerce;

import edu.hm.dako.ApiClient;
import edu.hm.dako.ApiException;
import edu.hm.dako.OrderServiceApi;
import edu.hm.dako.checkout.model.Basket;
import edu.hm.dako.model.*;
import edu.hm.dako.product.ProductServiceApi;
import edu.hm.dako.payment.PaymentServiceApi;
import edu.hm.dako.payment.model.Transaction;
import edu.hm.dako.product.model.Reservation;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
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
    DBService dbService;

    @Inject
    SecurityIdentity identity;

    @Inject
    JsonWebToken jwt;

    @Inject
    OrderMapper orderMapper;

    @Inject
    KeycloakOidcClient keycloakOidcClient;

    @Inject
    ApiClientsFactory apiClientsFactory;

    /**
     * Handles the creation of a new order from a validated basket.
     * Performs distributed transaction steps: confirm stock and link payment.
     *
     * @param basket The shopping basket from the checkout service.
     */
    public void handleNewOrder(final Basket basket) {
        if (dbService.existsByBasketId(basket.getBasketId())) {
            LOGGER.info("Order for basket " + basket.getBasketId() + " already exists. Skipping.");
            return;
        }

        UUID localOrderId = UUID.randomUUID();

        try {
            OrderEntity orderEntity = orderMapper.toEntity(basket, localOrderId);
            String token = "Bearer " + keycloakOidcClient.createToken("order-service", "order-service");

            Reservation updateStatus = new Reservation();
            updateStatus.setStatus("CONFIRMED");

            java.util.Map<String, String> headers = new java.util.HashMap<>();
            headers.put("Authorization", token);

            assert basket.getReservationId() != null;
            getProductServiceApi(token).confirmReservation(
                    basket.getReservationId(),
                    updateStatus,
                    headers
            );

            // NOCH MAL EIN/ AUSKOMMENTIEREN -----------------
//            Transaction updateRequest = new Transaction();
//            updateRequest.setOrderId(orderEntity.getOrderId());
//            assert basket.getPaymentId() != null;
//            getPaymentServiceApi(token).updateTransaction(basket.getPaymentId(), updateRequest);

            if (basket.getPaymentId() != null) {
                Transaction updateRequest = new Transaction();
                updateRequest.setOrderId(orderEntity.getOrderId());

                try {
                    // Versuche Payment Service aufzurufen
                    getPaymentServiceApi(token).updateTransaction(basket.getPaymentId(), updateRequest);
                    LOGGER.info("Payment transaction linked successfully.");
                } catch (ApiException e) {
                    // FIX: Wenn Payment Service "501 Not Implemented" sendet, ignorieren wir das,
                    // damit die Order trotzdem erstellt wird (Phase 3 Abschluss für Order Service).
                    if (e.getCode() == 501) {
                        LOGGER.warning("Payment Service returned 501 Not Implemented. Skipping Payment update to finish Order creation.");
                    } else {
                        // Andere Fehler (z.B. 500) werfen wir weiter
                        throw e;
                    }
                }
            } else {
                LOGGER.warning("Basket has no Payment ID! Skipping Payment update.");
            }
            // bis hier ---------------------------------------
            dbService.createOrder(orderEntity);
            LOGGER.info("Successfully created order with business ID: " + orderEntity.getOrderId());

        } catch (IOException e) {
            LOGGER.severe("Authentication with Keycloak failed: " + e.getMessage());
        } catch (ApiException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void cancelOrder(UUID orderId, String authorizationHeaderValue) {
        verifyUserIdentity();
        UUID userId = UUID.fromString(jwt.getSubject());
        OrderEntity entity = dbService.findOrderByOrderId(orderId);

        if (entity == null) {
            ErrorFactory.createAndThrow(Response.Status.NOT_FOUND, "Order not found", "Not Found");
            return;
        }

        if (!entity.getUserId().equals(userId)) {
            ErrorFactory.createAndThrow(Response.Status.FORBIDDEN, "Not your order", "Forbidden");
            return;
        }

        LOGGER.info("Cancelling order: " + orderId);

        try {
//            String serviceToken = "Bearer " + keycloakOidcClient.createToken("order-service", "order-service");
            String serviceTokenRaw = keycloakOidcClient.createToken("order-service", "order-service");
            String serviceToken = "Bearer " + serviceTokenRaw;
            if (entity.getReservationId() != null) {
                try {
                    getProductServiceApi(serviceToken).deleteReservation(entity.getReservationId());
                } catch (ApiException e) {
                    LOGGER.warning("Could not delete reservation (maybe already deleted): " + e.getMessage());
                }
            }

            if (entity.getPaymentId() != null) {
                // HIER NOCHMAL ÄNDERN
//                getPaymentServiceApi(authorizationHeaderValue).cancelTransaction(entity.getPaymentId());
                // BIS HIER
                try {
                    getPaymentServiceApi(serviceToken).cancelTransaction(entity.getPaymentId());
                } catch (ApiException e) {
                    // Robuster Umgang mit Fehlern (z.B. Payment Service kaputt/nicht fertig)
                    if (e.getCode() == 501 || e.getCode() == 404) {
                        LOGGER.warning("Payment Service returned " + e.getCode() + " on Cancel. Ignoring.");
                    } else {
                        LOGGER.severe("Failed to cancel payment: " + e.getMessage());
                        // Wir löschen die Order lokal trotzdem, damit der User nicht blockiert ist
                    }
                }
            }

            dbService.deleteOrder(entity);
            LOGGER.info("Order deleted successfully.");

        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public GetOrders200Response getOrders(final String authorizationHeaderValue) {
        verifyUserIdentity();
        UUID userId = UUID.fromString(jwt.getSubject());

        List<OrderEntity> entities = dbService.findOrdersByUserId(userId);
        List<Order> orders = entities.stream()
                .map(orderMapper::toOrder)
                .collect(Collectors.toList());

        GetOrders200Response response = new GetOrders200Response();
        response.setOrders(orders);
        return response;
    }

    private void verifyUserIdentity() {
        if (identity == null || identity.isAnonymous()) {
            ErrorFactory.createAndThrow(Response.Status.UNAUTHORIZED, "Unauthorized", "Unauthorized");
        }
    }

    private ProductServiceApi getProductServiceApi(final String token) {
        ApiClient apiClient = apiClientsFactory.getApiClient("http://localhost:8082");
        apiClient.addDefaultHeader("Authorization", token);
        return new ProductServiceApi(apiClient);
    }

    private PaymentServiceApi getPaymentServiceApi(final String token) {
        ApiClient apiClient = apiClientsFactory.getApiClient("http://localhost:8081");
        apiClient.addDefaultHeader("Authorization", token);
        return new PaymentServiceApi(apiClient);
    }
}