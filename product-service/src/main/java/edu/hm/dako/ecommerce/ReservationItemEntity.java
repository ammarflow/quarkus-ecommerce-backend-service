package edu.hm.dako.ecommerce;

import jakarta.persistence.*;
import java.util.UUID;

/**
 * Represents a single line item within a reservation, acting as the link between a product and the booked amount.
 */
@Entity
@Table(name = "ReservationItem")
public class ReservationItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private UUID productId;

    private Integer quantity;

    @ManyToOne
    @JoinColumn(name = "reservation_id", nullable = false)
    private ReservationEntity reservation;

    /**
     * Constructs a reservation entry pairing a product ID with its associated quantity.
     *
     * @param productId The target product's unique ID.
     * @param quantity  The volume of items to reserve.
     */
    public ReservationItemEntity(final UUID productId, final Integer quantity) {
        this.productId = productId;
        this.quantity = quantity;
    }

    protected ReservationItemEntity() {
    }

    public Long getId() {
        return id;
    }

    public UUID getProductId() {
        return productId;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public ReservationEntity getReservation() {
        return reservation;
    }

    public void setId(final Long id) {
        this.id = id;
    }

    public void setProductId(final UUID productId) {
        this.productId = productId;
    }

    public void setQuantity(final Integer quantity) {
        this.quantity = quantity;
    }

    public void setReservation(final ReservationEntity reservation) {
        this.reservation = reservation;
    }
}