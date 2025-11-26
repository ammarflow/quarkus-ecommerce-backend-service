package edu.hm.dako.ecommerce;

import jakarta.persistence.*;

import java.util.List;
import java.util.UUID;

/**
 * Represents a persisted basket in the checkout service.
 * Stores the checkout result for later retrieval by the Order Service.
 */
@Entity
public class BasketEntity {

    @Id
    private UUID basketId;

    private UUID userId;
    private double totalPrice;
    private String paymentStatus;
    private String reservationStatus;
    private boolean completed;

    private List<BasketItemEntity> items;

    @Id
    @SequenceGenerator(name = "basketSeq", sequenceName = "basket_id_seq", allocationSize = 1, initialValue = 1)
    @GeneratedValue(generator = "basketSeq")

    public UUID getBasketId() {
        return basketId;
    }

    public void setBasketId(UUID basketId) {
        this.basketId = basketId;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(UUID userId) {
        this.userId = userId;
    }

    public double getTotalPrice() {
        return totalPrice;
    }

    public void setTotalPrice(double totalPrice) {
        this.totalPrice = totalPrice;
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public String getReservationStatus() {
        return reservationStatus;
    }

    public void setReservationStatus(String reservationStatus) {
        this.reservationStatus = reservationStatus;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    @OneToMany(mappedBy = "basket", cascade = CascadeType.ALL, orphanRemoval = true)
    public List<BasketItemEntity> getItems() {
        return items;
    }

    public void setItems(List<BasketItemEntity> items) {
        this.items = items;
    }
}
