package edu.hm.dako.ecommerce;

import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

public class OrderItemEntity {
    private String productId;
    private String productName;
    private int quantity;
    private double pricePerItem;
    private String productType;

    @ManyToOne
    @JoinColumn(name = "order_ref_id")
    private OrderEntity order;

    public OrderItemEntity() {
    }

    public OrderItemEntity(String productId, String productName, int quantity, double pricePerItem, String productType) {
        this.productId = productId;
        this.productName = productName;
        this.quantity = quantity;
        this.pricePerItem = pricePerItem;
        this.productType = productType;
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public double getPricePerItem() {
        return pricePerItem;
    }

    public void setPricePerItem(double pricePerItem) {
        this.pricePerItem = pricePerItem;
    }

    public String getProductType() {
        return productType;
    }

    public void setProductType(String productType) {
        this.productType = productType;
    }

    public void setOrder(OrderEntity orderEntity) {
    }
}

