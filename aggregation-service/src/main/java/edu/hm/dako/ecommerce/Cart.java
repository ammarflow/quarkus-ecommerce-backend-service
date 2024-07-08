package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Represents the shopping cart of the user.
 */
public class Cart {
    @JsonProperty("cartItems")
    private List<CartItem> cartItems;

    public List<CartItem> getCartItems() {
        return cartItems;
    }

    public void setCartItems(final List<CartItem> cartItems) {
        this.cartItems = cartItems;
    }
}
