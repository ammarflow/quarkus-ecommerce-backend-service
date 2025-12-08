package edu.hm.dako.ecommerce;

import jakarta.persistence.*;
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

    @OneToMany(mappedBy = "reservation", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<ReservationItemEntity> items = new ArrayList<>();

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
    public void addItem(ReservationItemEntity item) {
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

    public void setId(UUID id) {
        this.id = id;
    }

    public void setItems(List<ReservationItemEntity> items) {
        this.items = items;
    }

    public void setStatus(ReservationStatus status) {
        this.status = status;
    }
}