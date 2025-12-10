package edu.hm.dako.ecommerce;

import edu.hm.dako.checkout.model.Basket;
import edu.hm.dako.checkout.model.BasketItem;
import edu.hm.dako.checkout.model.Product;
import edu.hm.dako.model.Order;
import edu.hm.dako.model.OrderItem;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * A utility class responsible for mapping data structures related to an order.
 */
@ApplicationScoped
public class OrderMapper {

    /**
     * Converts a transient {@link Basket} object into a persistent {@link OrderEntity}.
     *
     * @param basket The source basket object containing checkout details.
     * @param localOrderId The unique order ID generated locally for the new OrderEntity.
     * @return A fully populated {@link OrderEntity} ready for persistence.
     */
    public OrderEntity toEntity(final Basket basket, final UUID localOrderId) {
        OrderEntity newOrder = new OrderEntity();

        newOrder.setOrderId(localOrderId);
        newOrder.setUserId(basket.getUserId());
        newOrder.setBasketId(basket.getBasketId()); // NEU: Mapping der BasketId
        newOrder.setOrderTotalPrice(basket.getTotalPrice());
        newOrder.setPaymentId(basket.getPaymentId());

        if (basket.getReservationId() != null) {
            newOrder.setReservationIds(List.of(basket.getReservationId()));
        }

        newOrder.setItems(mapItems(basket.getBasketItems()));

        return newOrder;
    }

    /**
     * Converts a persistent {@link OrderEntity} to an API {@link Order} object.
     *
     * @param entity The entity from the database.
     * @return The Data Transfer Object for the API.
     */
    public Order toOrder(final OrderEntity entity) {
        if (entity == null) {
            return null;
        }
        Order order = new Order();
        order.setOrderId(entity.getOrderId());
        order.setOrderTotalPrice(entity.getOrderTotalPrice());
        order.setUserId(entity.getUserId());

        if (entity.getItems() != null) {
            List<OrderItem> orderItems = entity.getItems().stream()
                    .map(this::toOrderItem)
                    .collect(Collectors.toList());
            order.setItems(orderItems);
        }
        return order;
    }

    private OrderItem toOrderItem(final OrderItemEntity entityItem) {
        OrderItem item = new OrderItem();
        item.setProductId(entityItem.getProductId());
        item.setProductName(entityItem.getProductName());
        item.setQuantity(entityItem.getQuantity());
        item.setPricePerItem(entityItem.getPricePerItem());
        item.setLongDescription(entityItem.getLongDescription());
        item.setShortDescription(entityItem.getShortDescription());
        item.setProductType(entityItem.getProductType());
        return item;
    }

    private List<OrderItemEntity> mapItems(final List<BasketItem> basketItems) {
        List<OrderItemEntity> items = new ArrayList<>();
        if (basketItems == null) {
            return items;
        }

        for (BasketItem basketItem : basketItems) {
            Product p = basketItem.getProduct();
            if (p == null) {
                continue;
            }

            OrderItemEntity item = new OrderItemEntity();
            item.setProductId(p.getProductId());
            item.setProductName(p.getName());
            item.setPricePerItem(p.getPrice() != null ? p.getPrice() : 0.0);
            item.setProductType(p.getProductType());
            item.setShortDescription(p.getShortDesc());
            item.setLongDescription(p.getDescription());
            item.setQuantity(basketItem.getAmount());

            items.add(item);
        }
        return items;
    }
}