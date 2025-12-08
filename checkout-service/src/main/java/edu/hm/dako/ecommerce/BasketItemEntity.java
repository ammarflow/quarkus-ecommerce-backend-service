package edu.hm.dako.ecommerce;

import jakarta.persistence.*;

import java.util.UUID;

/**
 * Represents a single item inside a persisted basket.
 */
@Entity
public class BasketItemEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID basketItemId;

    @Column(nullable = false)
    private UUID productId;

    @Column(nullable = false)
    private int amount;

    private String name;
    private double price;
    private String shortDesc;
    private String description;
    private String productType;

    @ManyToOne
    @JoinColumn(name = "basketId", nullable = false)
    private BasketEntity basket;

    /**
     * Creates a new BasketItemEntity instance
     * with a generated unique identifier.
     */
    public BasketItemEntity() {
        this.basketItemId = UUID.randomUUID();
    }

    public UUID getBasketItemId() {
        return basketItemId;
    }

    public void setBasketItemId(final UUID basketItemId) {
        this.basketItemId = basketItemId;
    }

    public UUID getProductId() {
        return productId;
    }

    public void setProductId(final UUID productId) {
        this.productId = productId;
    }

    public int getAmount() {
        return amount;
    }

    public void setAmount(final int amount) {
        this.amount = amount;
    }

    public String getName() {
        return name;
    }

    public void setName(final String name) {
        this.name = name;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(final double price) {
        this.price = price;
    }

    public String getShortDesc() {
        return shortDesc;
    }

    public void setShortDesc(final String shortDesc) {
        this.shortDesc = shortDesc;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(final String description) {
        this.description = description;
    }

    public String getProductType() {
        return productType;
    }

    public void setProductType(final String productType) {
        this.productType = productType;
    }

    public BasketEntity getBasket() {
        return basket;
    }

    public void setBasket(final BasketEntity basket) {
        this.basket = basket;
    }
}
