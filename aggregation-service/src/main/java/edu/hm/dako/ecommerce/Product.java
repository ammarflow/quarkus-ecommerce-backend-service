package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Represents a product that should be sold in the online shop.
 */
public class Product {

    @JsonProperty("productId")
    private String id;

    @JsonProperty("name")
    private String name;

    @JsonProperty("stock")
    private int stock;

    @JsonProperty("price")
    private double price;

    @JsonProperty("shortDesc")
    private String shortDesc;

    @JsonProperty("description")
    private String description;

    @JsonProperty("type")
    private String type;

    public String getId() {
        return id;
    }

    public void setId(final String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(final String name) {
        this.name = name;
    }

    public int getStock() {
        return stock;
    }

    public void setStock(final int stock) {
        this.stock = stock;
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

    public String getType() {
        return type;
    }

    public void setType(final String type) {
        this.type = type;
    }
}
