package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Represents a single product entry in the shopping cart of the user.
 */
public class CartItem {

    @JsonProperty("id")
    private String id;
    @JsonProperty("amount")
    private int amount;

    @JsonProperty("product")
    private Product product;

    public String getId() {
        return id;
    }

    public void setId(final String id) {
        this.id = id;
    }

    public int getAmount() {
        return amount;
    }

    public void setAmount(final int amount) {
        this.amount = amount;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(final Product product) {
        this.product = product;
    }
}
