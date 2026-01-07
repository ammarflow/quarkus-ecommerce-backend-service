package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Represents the revenue of a single order for the webshop.
 */
public class Transaction {

    @JsonProperty("orderId")
    private String orderId;

    @JsonProperty("customerId")
    private String customerId;

    @JsonProperty("revenue")
    private double revenue;

    public String getOrderId() {
        return orderId;
    }

    public void setOrderId(final String orderId) {
        this.orderId = orderId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(final String customerId) {
        this.customerId = customerId;
    }

    public double getRevenue() {
        return revenue;
    }

    public void setRevenue(final double revenue) {
        this.revenue = revenue;
    }
}
