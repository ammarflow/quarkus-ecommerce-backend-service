package edu.hm.dako.ecommerce;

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
    @SequenceGenerator(name = "orderSeq", sequenceName = "order_id_seq", allocationSize = 1, initialValue = 1)
    @GeneratedValue(generator = "orderSeq")
    private UUID id;

    @Column(nullable = false, unique = true)
    private UUID orderId;

    @Column(nullable = false)
    private UUID userId;

    private double orderTotalPrice;
    private UUID paymentId;

    @Column(nullable = false, unique = true)
    private UUID basketId;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "order_reservation_ids", joinColumns = @JoinColumn(name = "order_id"))
    @Column(name = "reservation_id")
    private List<UUID> reservationIds = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private List<OrderItemEntity> items = new ArrayList<>();

    public UUID getId() {
        return id;
    }

    public void setId(final UUID id) {
        this.id = id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public void setOrderId(final UUID orderID) {
        this.orderId = orderID;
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

    public List<UUID> getReservationIds() {
        return reservationIds;
    }

    public void setReservationIds(final List<UUID> reservationIds) {
        this.reservationIds = reservationIds;
    }

    public List<OrderItemEntity> getItems() {
        return items;
    }

    public void setItems(final List<OrderItemEntity> items) {
        this.items = items;
    }
}