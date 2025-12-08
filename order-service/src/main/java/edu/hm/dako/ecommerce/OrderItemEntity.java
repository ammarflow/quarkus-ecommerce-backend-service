package edu.hm.dako.ecommerce;

import jakarta.persistence.*;

import java.util.UUID;

/**
 * Represents an Item within an e-commerce order, mapping to the "order_items" table.
 *
 * <p>This entity captures a snapshot of the product details (name, price, description)
 * at the time the order was placed, ensuring that the order history remains accurate
 * even if the original product catalog changes later.
 */
@Entity
@Table(name = "order_items")
public class OrderItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID productId;
    private String productName;
    private int quantity;
    private String shortDescription;
    private String longDescription;
    private double pricePerItem;
    private String productType;

    @ManyToOne
    @JoinColumn(name = "order_ref_id")
    private OrderEntity order;

    /**
     * The relationship mapping to the parent {@link OrderEntity}.
     * This defines the Many-to-One link: many items belong to one order.
     * The foreign key column is named 'order_ref_id'.
     */
    public OrderItemEntity() {
    }

    public void setOrder(OrderEntity order) {
        this.order = order;
    }

    public UUID getProductId() {
        return productId;
    }

    public void setProductId(final UUID productId) {
        this.productId = productId;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(final String productName) {
        this.productName = productName;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public String getShortDescription() {
        return shortDescription;
    }

    public void setShortDescription(final String shortDescription) {
        this.shortDescription = shortDescription;
    }

    public String getLongDescription() {
        return longDescription;
    }

    public void setLongDescription(final String longDescription) {
        this.longDescription = longDescription;
    }

    public double getPricePerItem() {
        return pricePerItem;
    }

    public void setPricePerItem(final double pricePerItem) {
        this.pricePerItem = pricePerItem;
    }

    public String getProductType() {
        return productType;
    }

    public void setProductType(final String productType) {
        this.productType = productType;
    }
}