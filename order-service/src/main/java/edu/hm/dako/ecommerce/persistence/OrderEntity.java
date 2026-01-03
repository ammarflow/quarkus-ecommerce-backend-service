package edu.hm.dako.ecommerce.persistence;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Represents an Order entity in the e-commerce system,
 * mapping to the "orders" table in the database.
 */
@Entity
@Table(name = "orders")
public class OrderEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "order_id")
    private UUID orderId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "basket_id", nullable = false, unique = true)
    private UUID basketId;

    private double orderTotalPrice;
    private UUID paymentId;

    @Column(name = "reservation_id")
    private UUID reservationId;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<OrderItemEntity> items = new ArrayList<>();

    public UUID getOrderId() {
        return orderId;
    }

    public void setOrderId(final UUID orderId) {
        this.orderId = orderId;
    }

    public UUID getId() {
        return id;
    }

    public void setId(final UUID id) {
        this.id = id;
    }

    public UUID getUserId() {
        return userId;
    }

    public void setUserId(final UUID userId) {
        this.userId = userId;
    }

    public double getOrderTotalPrice() {
        return orderTotalPrice;
    }

    public void setOrderTotalPrice(final double orderTotalPrice) {
        this.orderTotalPrice = orderTotalPrice;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(final UUID paymentId) {
        this.paymentId = paymentId;
    }

    public UUID getBasketId() {
        return basketId;
    }

    public void setBasketId(final UUID basketId) {
        this.basketId = basketId;
    }

    public UUID getReservationId() {
        return reservationId;
    }

    public void setReservationId(final UUID reservationId) {
        this.reservationId = reservationId;
    }

    public List<OrderItemEntity> getItems() {
        return items;
    }

    public void setItems(final List<OrderItemEntity> items) {
        this.items = items;
    }
}