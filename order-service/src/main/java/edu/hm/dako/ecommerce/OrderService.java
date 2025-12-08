package edu.hm.dako.ecommerce;

import edu.hm.dako.OrderServiceApi;
import edu.hm.dako.checkout.model.Basket;
import edu.hm.dako.model.*;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.util.*;
import java.util.logging.Logger;

/**
 * Service implementation for managing orders.
 *
 * <p>This service handles the lifecycle of orders including creation, retrieval,
 * and cancellation. It also enforces security checks to ensure only authorized
 * users can access or modify specific orders.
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
    private OrderMapper orderMapper;

    private void verifyThatUserIsLoggedIn() {
        if (identity == null || identity.isAnonymous() || identity.getPrincipal().getName() == null) {
            ErrorFactory.createAndThrow(Response.Status.UNAUTHORIZED, "Authentication required.", "Unauthorized");
        }
    }

    private boolean verifyThatUserIsInRole(final String roleName) {
        return identity != null && !identity.isAnonymous() && identity.hasRole(roleName);
    }

    private UUID getCurrentUserId() {
        try {
            return UUID.fromString(identity.getPrincipal().getName());
        } catch (IllegalArgumentException | NullPointerException e) {
            return UUID.randomUUID();
        }
    }

    @Override
    public GetOrders200Response getOrders(String authorizationHeaderValue) {
        verifyThatUserIsLoggedIn();

        List<OrderEntity> entities = dbService.findOrdersByUserId(getCurrentUserId());
        List<Order> apiOrders = new ArrayList<>();

        for (OrderEntity entity : entities) {
            Order dto = new Order();
            dto.setOrderId(entity.getOrderId());
            dto.setOrderTotalPrice(entity.getOrderTotalPrice());
            dto.setUserId(entity.getUserId());

            List<OrderItem> itemDtos = new ArrayList<>();
            if (entity.getItems() != null) {
                for (OrderItemEntity ie : entity.getItems()) {
                    OrderItem io = new OrderItem();
                    io.setProductId(ie.getProductId());
                    io.setProductName(ie.getProductName());
                    io.setQuantity(ie.getQuantity());
                    io.setPricePerItem(ie.getPricePerItem());
                    itemDtos.add(io);
                }
            }
            dto.setItems(itemDtos);
            apiOrders.add(dto);
        }

        GetOrders200Response response = new GetOrders200Response();
        response.setOrders(apiOrders);
        return response;
    }

    @Override
    @SuppressWarnings("checkstyle:IllegalCatch")
    public void cancelOrder(String orderIdString, String authorizationHeaderValue) {
        verifyThatUserIsLoggedIn();

        UUID orderId;
        try {
            orderId = UUID.fromString(orderIdString);
        } catch (IllegalArgumentException e) {
            ErrorFactory.createAndThrow(Response.Status.BAD_REQUEST, "Invalid Order ID format.", "Bad Request");
            return;
        }

        OrderEntity order = dbService.findOrderByOrderId(orderId);
        if (order == null) {
            ErrorFactory.createAndThrow(Response.Status.NOT_FOUND, "Order not found.", "Not Found");
        }

        boolean isOwner = getCurrentUserId().equals(order.getUserId());
        boolean isAdmin = verifyThatUserIsInRole("webshopadmin");
        if (!isOwner && !isAdmin) {
            ErrorFactory.createAndThrow(Response.Status.FORBIDDEN, "Permission denied.", "Forbidden");
        }

        try {
            dbService.deleteOrder(order);
        } catch (Exception e) {
            LOGGER.severe("Error deleting order: " + e.getMessage());
            ErrorFactory.createAndThrow(Response.Status.INTERNAL_SERVER_ERROR, "Database Error", "Internal Server Error");
        }
    }

    /**
     * Processes a new order from a shopping basket.
     *
     * <p>Converts the basket items into a persistent order entity and saves it
     * to the database. If creation fails, the transaction is rolled back.
     *
     * @param basket The shopping basket containing items to order.
     */
    @SuppressWarnings("checkstyle:IllegalCatch")
    public void handleNewOrder(Basket basket) {
        UUID localOrderId = UUID.randomUUID();

        try {
            OrderEntity newOrder = orderMapper.toEntity(basket, localOrderId);
            dbService.createOrder(newOrder);
            LOGGER.info("Order created successfully: " + localOrderId);
        } catch (Exception e) {
            LOGGER.severe("Order creation failed: " + e.getMessage());
            throw new RuntimeException("Order creation failed", e);
        }
    }
}