package edu.hm.dako.ecommerce;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The primary record tracking the status and contents of a stock reservation.
 */
@Entity
@Table(name = "Reservation")
public class ReservationEntity {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    private ReservationStatus status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime creationTimestamp;

    @OneToMany(mappedBy = "reservation", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<ReservationItemEntity> items = new ArrayList<>();

    /**
     * Initializes the entity and immediately stamps the current system time to track the reservation's validity window.
     */
    public ReservationEntity() {
        this.creationTimestamp = LocalDateTime.now();
    }

    /**
     * Dictates the current phase in the reservation's lifecycle, from initial request to final outcome.
     */
    public enum ReservationStatus {
        PENDING, CONFIRMED, CANCELLED
    }

    /**
     * Binds a line item to this reservation, establishing the necessary parent-child relationship.
     * @param item The specific line item entity to be linked to this reservation.
     */
    public void addItem(final ReservationItemEntity item) {
        items.add(item);
        item.setReservation(this);
    }

    public UUID getId() {
        return id;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public List<ReservationItemEntity> getItems() {
        return items;
    }

    public LocalDateTime getCreationTimestamp() {
        return creationTimestamp;
    }

    public void setId(final UUID id) {
        this.id = id;
    }

    public void setItems(final List<ReservationItemEntity> items) {
        this.items = items;
    }

    public void setStatus(final ReservationStatus status) {
        this.status = status;
    }

    public void setCreationTimestamp(final LocalDateTime creationTimestamp) {
        this.creationTimestamp = creationTimestamp;
    }
}