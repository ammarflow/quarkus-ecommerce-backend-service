package edu.hm.dako.ecommerce;

import edu.hm.dako.checkout.model.Basket;
import edu.hm.dako.checkout.model.BasketItem;
import edu.hm.dako.checkout.model.Product;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class OrderMapper {

    public OrderEntity toEntity(Basket basket, UUID localOrderId) {
        OrderEntity newOrder = new OrderEntity();

        newOrder.setOrderId(localOrderId);
        newOrder.setOrderTotalPrice(basket.getTotalPrice());

        newOrder.setUserId(basket.getUserId());

        newOrder.setPaymentId(basket.getPaymentId());

        newOrder.setReservationIds(List.of(basket.getReservationId()));

        newOrder.setItems(mapItems(basket.getBasketItems()));

        return newOrder;
    }

    private List<OrderItemEntity> mapItems(List<BasketItem> basketItems) {
        List<OrderItemEntity> items = new ArrayList<>();

        for (BasketItem basketItem : basketItems) {
            Product p = basketItem.getProduct();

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