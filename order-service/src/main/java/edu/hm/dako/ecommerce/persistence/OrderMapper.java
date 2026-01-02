package edu.hm.dako.ecommerce.persistence;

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
 * Maps between API models and persistent entities for the Order Service.
 */
@ApplicationScoped
public class OrderMapper {

    /**
     * Maps a Basket to a new OrderEntity.
     *
     * @param basket The source basket from the Checkout Service.
     * @param orderId The unique UUID to be assigned to the new order entity.
     * @return A populated OrderEntity.
     */
    public OrderEntity toEntity(final Basket basket, final UUID orderId) {
        OrderEntity orderEntity = new OrderEntity();

        orderEntity.setOrderId(orderId);
        orderEntity.setUserId(basket.getUserId());
        orderEntity.setBasketId(basket.getBasketId());
        orderEntity.setOrderTotalPrice(basket.getTotalPrice());
        orderEntity.setPaymentId(basket.getPaymentId());
        orderEntity.setReservationId(basket.getReservationId());

        orderEntity.setItems(mapItemsToEntities(basket.getBasketItems(), orderEntity));

        return orderEntity;
    }

    /**
     * Converts an OrderEntity to the API Order model.
     *
     * @param orderEntity The persistent entity.
     * @return The API model.
     */
    public Order toOrder(final OrderEntity orderEntity) {
        if (orderEntity == null) {
            return null;
        }
        Order order = new Order();
        order.setOrderId(orderEntity.getOrderId());
        order.setOrderTotalPrice(orderEntity.getOrderTotalPrice());
        order.setUserId(orderEntity.getUserId());

        if (orderEntity.getItems() != null) {
            List<OrderItem> items = orderEntity.getItems().stream()
                    .map(this::toOrderItem)
                    .collect(Collectors.toList());
            order.setItems(items);
        }
        return order;
    }

    private OrderItem toOrderItem(final OrderItemEntity itemEntity) {
        OrderItem orderItem = new OrderItem();
        orderItem.setProductId(itemEntity.getProductId());
        orderItem.setProductName(itemEntity.getProductName());
        orderItem.setQuantity(itemEntity.getQuantity());
        orderItem.setPricePerItem(itemEntity.getPricePerItem());
        orderItem.setShortDescription(itemEntity.getShortDescription());
        orderItem.setLongDescription(itemEntity.getLongDescription());
        orderItem.setProductType(itemEntity.getProductType());
        return orderItem;
    }

    private List<OrderItemEntity> mapItemsToEntities(final List<BasketItem> basketItems, final OrderEntity order) {
        List<OrderItemEntity> entities = new ArrayList<>();
        if (basketItems == null) {
            return entities;
        }

        for (BasketItem basketItem : basketItems) {
            Product product = basketItem.getProduct();

            OrderItemEntity itemEntity = new OrderItemEntity();
            itemEntity.setOrder(order);
            itemEntity.setProductId(product.getProductId());
            itemEntity.setProductName(product.getName());
            itemEntity.setPricePerItem(product.getPrice() != null ? product.getPrice() : 0.0);
            itemEntity.setQuantity(basketItem.getAmount());
            itemEntity.setShortDescription(product.getShortDesc());
            itemEntity.setLongDescription(product.getDescription());
            itemEntity.setProductType(product.getProductType());

            entities.add(itemEntity);
        }
        return entities;
    }
}