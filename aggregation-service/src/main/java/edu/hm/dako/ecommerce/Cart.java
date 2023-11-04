package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public class Cart {
    @JsonProperty("cartItems")
    private List<CartItem> cartItems;
}
