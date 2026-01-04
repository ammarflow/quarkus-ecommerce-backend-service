package edu.hm.dako.ecommerce.validation;

import edu.hm.dako.model.Basket;
import edu.hm.dako.model.BasketItem;
import edu.hm.dako.product.model.Reservation;
import edu.hm.dako.product.model.ReservationItem;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.*;

/**
 * Validates that a reservation snapshot matches a basket request.
 */
@ApplicationScoped
public class ReservationSnapshotValidator {

    /**
     * Returns basket items and ensures: not null, not empty, no null entries, no duplicate product ids.
     *
     * @param basket basket request payload
     * @return validated list of basket items
     * @throws IllegalArgumentException if validation fails
     */
    private List<BasketItem> requireBasketItems(final Basket basket) {
        final List<BasketItem> items = Objects.requireNonNull(
                basket.getBasketItems(),
                "basket_items must not be null"
        );

        if (items.isEmpty()) {
            throw new IllegalArgumentException("basket_items must not be empty");
        }

        final Set<UUID> seenProductIds = new HashSet<>();
        for (BasketItem item : items) {
            if (item == null) {
                throw new IllegalArgumentException("basket_items must not contain null entries");
            }

            final UUID productId = requireProductId(item);
            if (!seenProductIds.add(productId)) {
                throw new IllegalArgumentException("basket_items contains duplicate product_id " + productId);
            }
        }

        return items;
    }

    /**
     * Extracts and validates product id from a basket item.
     *
     * @param item basket item
     * @return product id
     * @throws IllegalArgumentException if product or product_id is missing
     */
    private UUID requireProductId(final BasketItem item) {
        if (item.getProduct() == null || item.getProduct().getProductId() == null) {
            throw new IllegalArgumentException("product.product_id must be set");
        }
        return item.getProduct().getProductId();
    }

    /**
     * Requires amount to be present and >= 1.
     *
     * @param item basket item
     * @throws IllegalArgumentException if amount is missing or <= 0
     */
    private void requireAmount(final BasketItem item) {
        if (item.getAmount() == null || item.getAmount() <= 0) {
            throw new IllegalArgumentException("amount must be >= 1");
        }
    }

    /**
     * Ensures a non-blank snapshot name is present.
     *
     * @param resItem   reservation item
     * @param productId product id (for error messages)
     * @throws IllegalStateException if missing/blank
     */
    private void requireSnapshotName(final ReservationItem resItem, final UUID productId) {
        final String name = resItem.getName();
        if (name == null || name.isBlank()) {
            throw new IllegalStateException("Missing snapshot name for product_id " + productId);
        }
    }

    /**
     * Ensures a snapshot price is present.
     *
     * @param resItem   reservation item
     * @param productId product id (for error messages)
     * @throws IllegalStateException if missing
     */
    private void requireSnapshotPrice(final ReservationItem resItem, final UUID productId) {
        final Double price = resItem.getPrice();
        if (price == null) {
            throw new IllegalStateException("Missing snapshot price for product_id " + productId);
        }
    }

    /**
     * Builds an index of reservation items by product id.
     *
     * @param reservation reservation snapshot
     * @return map from product id to reservation item
     * @throws IllegalStateException if items are missing/empty, contain null entries or duplicate product ids
     */
    private Map<UUID, ReservationItem> buildReservationIndex(final Reservation reservation) {
        final List<ReservationItem> items = Objects.requireNonNull(
                reservation.getItems(),
                "reservation.items must not be null"
        );

        if (items.isEmpty()) {
            throw new IllegalStateException("reservation.items must not be empty");
        }

        final Map<UUID, ReservationItem> index = new HashMap<>(items.size());
        for (ReservationItem item : items) {
            if (item == null) {
                throw new IllegalStateException("reservation.items must not contain null entries");
            }

            final UUID productId = Objects.requireNonNull(
                    item.getProductId(),
                    "reservation item product_id must not be null"
            );

            if (index.put(productId, item) != null) {
                throw new IllegalStateException("reservation contains duplicate product_id " + productId);
            }
        }

        return index;
    }

    /**
     * Validates basket/reservation consistency and returns an index for pricing.
     *
     * @param basket      basket request payload
     * @param reservation reservation snapshot returned by Product Service
     * @return reservation items indexed by product id
     * @throws NullPointerException     if basket or reservation is null
     * @throws IllegalArgumentException if basket payload is invalid
     * @throws IllegalStateException    if reservation snapshot is invalid/inconsistent
     */
    public Map<UUID, ReservationItem> validateAndToIndex(final Basket basket, final Reservation reservation) {
        Objects.requireNonNull(basket, "basket must not be null");
        Objects.requireNonNull(reservation, "reservation must not be null");

        final List<BasketItem> basketItems = requireBasketItems(basket);
        final Map<UUID, ReservationItem> reservationIndex = buildReservationIndex(reservation);

        for (BasketItem basketItem : basketItems) {
            final UUID productId = requireProductId(basketItem);
            requireAmount(basketItem);

            final ReservationItem resItem = reservationIndex.get(productId);
            if (resItem == null) {
                throw new IllegalStateException("Missing reservation item for product_id " + productId);
            }

            requireSnapshotName(resItem, productId);
            requireSnapshotPrice(resItem, productId);
        }

        return reservationIndex;
    }
}