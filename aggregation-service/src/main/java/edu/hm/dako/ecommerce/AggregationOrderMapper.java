package edu.hm.dako.ecommerce;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.ArrayList;
import java.util.List;

/**
 * Maps the Order model from the Order Service API (Client)
 * to the internal Aggregation Service model (Frontend).
 *
 * @author Student Name
 */
@ApplicationScoped
public class AggregationOrderMapper {

    /**
     * Converts the generated API Order model to the local Frontend Order model.
     *
     * @param clientOrder The order object from the Order Service client.
     * @return The order object for the frontend.
     */
    public Order toLocalOrder(final edu.hm.dako.order.model.Order clientOrder) {
        if (clientOrder == null) {
            return null;
        }

        final Order order = new Order();

        order.setOrderId(clientOrder.getOrderId().toString());

        if (clientOrder.getUserId() != null) {
            order.setUserId(clientOrder.getUserId().toString());
        }

        order.setTotalPrice(clientOrder.getOrderTotalPrice());

        final List<OrderItem> localItems = new ArrayList<>();
        for (edu.hm.dako.order.model.OrderItem clientItem : clientOrder.getItems()) {
            localItems.add(mapOrderItem(clientItem));
        }
        order.setItems(localItems);

        return order;
    }

    /**
     * Maps a single API OrderItem to the local Frontend OrderItem.
     *
     * @param clientItem The item from the Order Service.
     * @return The item for the frontend.
     */
    private OrderItem mapOrderItem(final edu.hm.dako.order.model.OrderItem clientItem) {
        final OrderItem item = new OrderItem();

        item.setProductId(clientItem.getProductId().toString());

        item.setName(clientItem.getProductName());
        item.setType(clientItem.getProductType());
        item.setShortDesc(clientItem.getShortDescription());
        item.setDescription(clientItem.getLongDescription());

        item.setPrice(clientItem.getPricePerItem());
        item.setQuantity(clientItem.getQuantity());

        return item;
    }
}