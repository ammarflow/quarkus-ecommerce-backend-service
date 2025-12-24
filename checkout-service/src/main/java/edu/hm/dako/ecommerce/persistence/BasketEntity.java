package edu.hm.dako.ecommerce.persistence;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * JPA entity representing a stored basket in the checkout service.
 * The Order Service can later retrieve this basket by its ID.
 */
@Entity
@Table(name = "baskets")
public class BasketEntity {

    @Id
    @Column(name = "basket_id", nullable = false, updatable = false)
    private UUID basketId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "total_price", nullable = false)
    private double totalPrice;

    @Column(name = "payment_id")
    private UUID paymentId;

    @Column(name = "reservation_id")
    private UUID reservationId;

    @OneToMany(mappedBy = "basket", cascade = CascadeType.ALL,
            orphanRemoval = true, fetch = FetchType.LAZY)
    private List<BasketItemEntity> basketItems = new ArrayList<>();

    /**
     * Creates an empty BasketEntity instance
     * with a generated unique identifier if not already given.
     */
    public BasketEntity() {
        if (this.basketId == null) {
            this.basketId = UUID.randomUUID();
        }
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

    public List<BasketItemEntity> getBasketItems() {
        return basketItems;
    }

    /**
     * Replaces the list of items belonging to this basket.
     * Used by the mapper to attach all BasketItemEntity instances.
     *
     * @param basketItems list of BasketItemEntity to associate with this basket
     */
    public void setBasketItems(final List<BasketItemEntity> basketItems) {
        this.basketItems.clear();
        if (basketItems != null) {
            for (BasketItemEntity basketItem : basketItems) {
                addItem(basketItem);
            }
        }
    }

    /**
     * Adds a single item to this basket and updates
     * the back reference of the item to point to this basket.
     *
     * @param basketItem the item to add to this basket
     */
    private void addItem(final BasketItemEntity basketItem) {
        basketItems.add(basketItem);
        basketItem.setBasket(this);
    }
}
