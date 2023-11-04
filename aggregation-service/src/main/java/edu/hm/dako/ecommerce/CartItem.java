package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.annotation.JsonProperty;

public class CartItem {

    @JsonProperty("id")
    private String id;
    @JsonProperty("amount")
    private int amount;

    @JsonProperty("product")
    private Product product;

}
