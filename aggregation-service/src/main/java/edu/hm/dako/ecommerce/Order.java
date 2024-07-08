package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Represents an order of the user.
 */
public class Order {

    @JsonProperty("orderId")
    private long orderId;

    @JsonProperty("userId")
    private long userId;

    @JsonProperty("totalPrice")
    private double totalPrice;

    @JsonProperty("items")
    private List<OrderItem> items;

    public long getOrderId() {
        return orderId;
    }

    public void setOrderId(final long orderId) {
        this.orderId = orderId;
    }

    public long getUserId() {
        return userId;
    }

    public void setUserId(final long userId) {
        this.userId = userId;
    }

    public double getTotalPrice() {
        return totalPrice;
    }

    public void setTotalPrice(final double totalPrice) {
        this.totalPrice = totalPrice;
    }

    public List<OrderItem> getItems() {
        return items;
    }

    public void setItems(final List<OrderItem> items) {
        this.items = items;
    }
}
