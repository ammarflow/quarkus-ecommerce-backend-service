package edu.hm.dako.ecommerce;

import edu.hm.dako.checkout.model.Basket;
import edu.hm.dako.checkout.model.BasketItem;
import edu.hm.dako.checkout.model.Product;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A utility class responsible for mapping data structures related to an order.
 *
 * <p>It converts the transient business model of a {@link Basket} (received from the
 * checkout service) into the persistent {@link OrderEntity} used for storage
 * in the e-commerce database.
 */
@ApplicationScoped
public class OrderMapper {

    /**
     * Converts a transient {@link Basket} object into a persistent {@link OrderEntity}.
     *
     * <p>This method performs the main conversion, setting common order attributes
     * like total price, user ID, payment ID, and initializing the list of order items.
     *
     * @param basket The source basket object containing checkout details.
     * @param localOrderId The unique order ID generated locally for the new OrderEntity.
     * @return A fully populated {@link OrderEntity} ready for persistence.
     */
    public OrderEntity toEntity(Basket basket, final UUID localOrderId) {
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