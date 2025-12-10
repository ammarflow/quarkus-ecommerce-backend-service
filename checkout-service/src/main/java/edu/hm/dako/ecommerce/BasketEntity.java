package edu.hm.dako.ecommerce;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Represents a persisted basket in the checkout service.
 * Stores the basket for later retrieval by the Order Service.
 */
@Entity
public class BasketEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID basketId;

    @Column(nullable = false)
    private UUID userId;
    private double totalPrice;
    private UUID paymentId;
    private UUID reservationId;

    @OneToMany(mappedBy = "basket", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BasketItemEntity> items = new ArrayList<>();

    /**
     * Creates an empty BasketEntity instance.
     * with a generated unique identifier.
     */
    public BasketEntity() {
        this.basketId = UUID.randomUUID();
    }

    public UUID getBasketId() {
        return basketId;
    }

    public void setBasketId(final UUID basketId) {
        this.basketId = basketId;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(final UUID userId) {
        this.userId = userId;
    }

    public double getTotalPrice() {
        return totalPrice;
    }

    public void setTotalPrice(final double totalPrice) {
        this.totalPrice = totalPrice;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(final UUID paymentId) {
        this.paymentId = paymentId;
    }

    public UUID getReservationId() {
        return reservationId;
    }

    public void setReservationId(final UUID reservationId) {
        this.reservationId = reservationId;
    }

    public List<BasketItemEntity> getItems() {
        return items;
    }

    public void setItems(final List<BasketItemEntity> items) {
        this.items = items;
    }
}
