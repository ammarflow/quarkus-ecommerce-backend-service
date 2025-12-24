package edu.hm.dako.ecommerce.persistence;

import jakarta.persistence.*;

import java.util.UUID;

/**
 * Represents a single item inside a persisted basket entity.
 */
@Entity
@Table(name = "basket_items")
public class BasketItemEntity {

    @Id
    @Column(name = "basket_item_id", nullable = false, updatable = false)
    private UUID basketItemId;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "amount", nullable = false)
    private int amount;

    @Column(name = "name")
    private String name;

    @Column(name = "price", nullable = false)
    private double price;

    @Column(name = "short_desc")
    private String shortDesc;

    @Column(name = "description")
    private String description;

    @Column(name = "product_type")
    private String productType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "basket_id", nullable = false)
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
