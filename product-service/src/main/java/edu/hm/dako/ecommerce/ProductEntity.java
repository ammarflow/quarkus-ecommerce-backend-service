package edu.hm.dako.ecommerce;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * Represents a product entity in the database.
 *
 * <p>
 * This entity maps to the "Product" table and stores all relevant information
 * regarding a product, such as pricing, stock availability, and descriptions.
 * The unique identifier is stored as a UUID.
 * </p>
 */
@Entity
@Table(name = "Product")
public class ProductEntity {

    @Id
    private UUID id;

    private String name;
    private Double price;
    private String productType;
    private Integer stock;

    @Column(length = 500)
    private String shortDescription;

    @Column(length = 4000)
    private String description;

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Double getPrice() {
        return price;
    }

    public String getProductType() {
        return productType;
    }

    public Integer getStock() {
        return stock;
    }

    public String getShortDescription() {
        return shortDescription;
    }

    public String getDescription() {
        return description;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setProductType(String productType) {
        this.productType = productType;
    }

    public void setStock(Integer stock) {
        this.stock = stock;
    }

    public void setShortDescription(String shortDescription) {
        this.shortDescription = shortDescription;
    }

    public void setPrice(Double price) {
        this.price = price;
    }
}