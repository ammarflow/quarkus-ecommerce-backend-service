package edu.hm.dako.ecommerce;

import jakarta.persistence.*;

/**
 * Represents a single item inside a persisted basket.
 */
@Entity
public class BasketItemEntity {

    private Long id;
    private String productId;
    private int amount;
    private double price;
    private BasketEntity basket;

    @Id
    @SequenceGenerator(name = "basketItemSeq", sequenceName = "basket_item_id_seq", allocationSize = 1, initialValue = 1)
    @GeneratedValue(generator = "basketItemSeq")
    public Long getId() {
        return id;
    }

    public void setId(final Long id) {
        this.id = id;
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public int getAmount() {
        return amount;
    }

    public void setAmount(int amount) {
        this.amount = amount;
    }

    @ManyToOne
    @JoinColumn(name = "basket_id")
    public BasketEntity getBasket() {
        return basket;
    }

    public void setBasket(BasketEntity basket) {
        this.basket = basket;
    }
}
