package edu.hm.dako.ecommerce;

import edu.hm.dako.OrderServiceApi;
import edu.hm.dako.checkout.model.Basket;
import edu.hm.dako.model.*;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.PersistenceException;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.*;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Service implementation for managing orders.
 *
 * <p>This service handles the lifecycle of orders including creation, retrieval,
 * and cancellation. It adheres to the generated OrderServiceApi interface.
 */
@ApplicationScoped
@Transactional
public class OrderService implements OrderServiceApi {
    private static final Logger LOGGER = Logger.getLogger(OrderService.class.getName());

    @Inject
    private DBService dbService;

    @Inject
    private SecurityIdentity identity;

    @Inject
    private JsonWebToken jwt;

    @Inject
    private OrderMapper orderMapper;

    /**
     * Extracts the User UUID directly from the JWT Subject.
     *
     * @return The UUID of the currently logged-in user or a random UUID if parsing fails.
     */
    private UUID getCurrentUserId() {
        if (jwt == null || jwt.getSubject() == null) {
            return UUID.randomUUID();
        }
        String subject = jwt.getSubject();
        try {
            return UUID.fromString(subject);
        } catch (IllegalArgumentException e) {
            LOGGER.warning("JWT Subject could not be parsed to UUID: " + subject);
            return UUID.randomUUID();
        }
    }

    private void verifyThatUserIsLoggedIn() {
        if (identity == null || identity.isAnonymous()) {
            ErrorFactory.createAndThrow(Response.Status.UNAUTHORIZED,
                    "Authentication required", "Unauthorized");
        }
    }

    private boolean verifyThatUserIsInRole(final String roleName) {
        return identity != null && !identity.isAnonymous() && identity.hasRole(roleName);
    }

    @Override
    public GetOrders200Response getOrders(String authorizationHeaderValue) {
        verifyThatUserIsLoggedIn();

        UUID userId = getCurrentUserId();
        List<OrderEntity> entities = dbService.findOrdersByUserId(userId);

        List<Order> apiOrders = entities.stream()
                .map(orderMapper::toOrder)
                .collect(Collectors.toList());

        GetOrders200Response response = new GetOrders200Response();
        response.setOrders(apiOrders);
        return response;
    }

    @Override
    public void cancelOrder(final String orderIdString, final String authorizationHeaderValue) {
        verifyThatUserIsLoggedIn();

        UUID orderId;
        try {
            orderId = UUID.fromString(orderIdString);
        } catch (IllegalArgumentException e) {
            ErrorFactory.createAndThrow(Response.Status.BAD_REQUEST,
                    "Invalid Order ID format.", "Bad Request");
            return;
        }

        OrderEntity entity = dbService.findOrderByOrderId(orderId);
        if (entity == null) {
            ErrorFactory.createAndThrow(Response.Status.NOT_FOUND,
                    "Order not found.", "Not Found");
            return;
        }

        boolean isOwner = getCurrentUserId().equals(entity.getUserId());
        boolean isAdmin = verifyThatUserIsInRole("webshopadmin");

        if (!isOwner && !isAdmin) {
            ErrorFactory.createAndThrow(Response.Status.FORBIDDEN,
                    "Permission denied.", "Forbidden");
        }

        LOGGER.info("Calling Product Service to cancel reservations: " + entity.getReservationIds());
        LOGGER.info("Calling Payment Service to refund payment: " + entity.getPaymentId());

        try {
            dbService.deleteOrder(entity);
            LOGGER.info("Order deleted successfully: " + orderId);
        } catch (PersistenceException e) {
            LOGGER.severe("Database error deleting order: " + e.getMessage());
            ErrorFactory.createAndThrow(Response.Status.INTERNAL_SERVER_ERROR,
                    "Database Error", "Internal Server Error");
        }
    }

    /**
     * Processes a new order from a shopping basket (Called by Kafka Consumer).
     *
     * <p>Converts the basket items into a persistent order entity and saves it
     * to the database. Catches persistence errors specifically.
     *
     * @param basket The shopping basket containing items to order.
     */
    public void handleNewOrder(final Basket basket) {
        UUID localOrderId = UUID.randomUUID();

        try {
            OrderEntity newOrder = orderMapper.toEntity(basket, localOrderId);

            LOGGER.info("Product Service confirmed reservation: " + basket.getReservationId());
            LOGGER.info("Payment Service linked payment " + basket.getPaymentId() + " to Order " + localOrderId);

            dbService.createOrder(newOrder);
            LOGGER.info("Order created successfully: " + localOrderId);
        } catch (PersistenceException e) {
            LOGGER.severe("Database failed to create order: " + e.getMessage());
            throw e;
        }
    }
}