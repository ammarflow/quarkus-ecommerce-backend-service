package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.annotation.JsonProperty;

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

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getStock() {
        return stock;
    }

    public void setStock(int stock) {
        this.stock = stock;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public String getShortDesc() {
        return shortDesc;
    }

    public void setShortDesc(String shortDesc) {
        this.shortDesc = shortDesc;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
