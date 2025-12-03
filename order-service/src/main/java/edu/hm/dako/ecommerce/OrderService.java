package edu.hm.dako.ecommerce;

import edu.hm.dako.OrderServiceApi;
// import edu.hm.dako.model.HelloWorldData;
import edu.hm.dako.model.*;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;

import java.util.*;
import java.util.logging.Logger;

/**
 * This class implements the REST endpoints described in the
 * src/main/resources/order-openapi.yaml Open API specification.
 */
@ApplicationScoped
@Transactional
public class OrderService implements OrderServiceApi {
    private static final Logger LOGGER = Logger.getLogger(OrderService.class.getName());

    @Inject
    private DBService dbService;

    @Inject
    private SecurityIdentity identity;

    private boolean verifyThatUserIsLoggedIn() throws WebApplicationException {
        return identity != null && !identity.isAnonymous() && identity.getPrincipal().getName() != null;
    }

    private boolean verifyThatUserIsInRole(final String roleName) {
        return verifyThatUserIsLoggedIn() && identity.hasRole(roleName);
    }

    private UUID getCurrentUserId() {
        String tokenString = identity.getPrincipal().getName();
        try {
            return UUID.fromString(tokenString);
        } catch (IllegalArgumentException e) {
            LOGGER.warning("Token User-ID ist keine UUID: " + tokenString);
            return UUID.randomUUID();
        }
    }

    @Override
    public GetOrders200Response getOrders(String authorizationHeaderValue) {
        if (!verifyThatUserIsLoggedIn()) {
            throw new WebApplicationException("User is not logged in", Response.Status.UNAUTHORIZED);
        }
        UUID userId = getCurrentUserId();

        LOGGER.info("Fetching orders for user: " + userId);

        List<OrderEntity> entities = dbService.findOrdersByUserId(userId);

        List<Order> apiOrders = new ArrayList<>();

        for (OrderEntity entity : entities) {
            Order dto = new Order();

            dto.setOrderId(entity.getOrderId());
            dto.setOrderTotalPrice(entity.getOrderTotalPrice());
            dto.setUserId(entity.getUserId());

            List<OrderItem> itemDtos = new ArrayList<>();
            if (entity.getItems() != null) {
                for (OrderItemEntity itemEntity : entity.getItems()) {
                    OrderItem itemDto = new OrderItem();

                    itemDto.setProductId(itemEntity.getProductId());
                    itemDto.setProductName(itemEntity.getProductName());
                    itemDto.setQuantity(itemEntity.getQuantity());
                    itemDto.setPricePerItem(itemEntity.getPricePerItem());

                    itemDtos.add(itemDto);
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
    public void cancelOrder(String orderId, String authorizationHeaderValue) {
        if (!verifyThatUserIsLoggedIn()) {
            throw new WebApplicationException("User not logged in", Response.Status.UNAUTHORIZED);
        }

        UUID id = UUID.fromString(orderId);
        UUID userId = UUID.fromString(identity.getPrincipal().getName());

        LOGGER.info("Request to cancel order: " + id);

        OrderEntity order = dbService.findOrderByOrderId(id);

        if (order == null) {
            throw new WebApplicationException("Order not found", Response.Status.NOT_FOUND);
        }

        boolean isOwner = userId.equals(order.getUserId());
        boolean isAdmin = verifyThatUserIsInRole("webshopadmin");

        if (!isOwner && !isAdmin) {
            throw new WebApplicationException("Forbidden: Not your order", Response.Status.FORBIDDEN);
        }

        dbService.deleteOrder(order);
    }

}
