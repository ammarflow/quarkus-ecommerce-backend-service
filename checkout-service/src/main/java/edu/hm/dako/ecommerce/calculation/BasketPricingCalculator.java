package edu.hm.dako.ecommerce.calculation;

import edu.hm.dako.model.Basket;
import edu.hm.dako.model.BasketItem;
import edu.hm.dako.product.model.ReservationItem;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Calculates basket totals using reservation snapshot prices.
 *
 * <p>Precondition: basket and reservationIndex were validated by {@code ReservationSnapshotValidator}.</p>
 */
@ApplicationScoped
public class BasketPricingCalculator {

    /**
     * Calculates total = sum(amount * snapshotPrice).
     *
     * @param basket           basket request payload (validated)
     * @param reservationIndex reservation items indexed by product id (validated)
     * @return total amount
     * @throws NullPointerException if basket or reservationIndex is null
     */
    public double calculateTotal(final Basket basket,
                                 final Map<UUID, ReservationItem> reservationIndex) {

        Objects.requireNonNull(basket, "basket must not be null");
        Objects.requireNonNull(reservationIndex, "reservationIndex must not be null");

        final List<BasketItem> items = Objects.requireNonNull(
                basket.getBasketItems(),
                "basket_items must not be null"
        );

        double total = 0.0;
        for (BasketItem item : items) {
            final UUID productId = Objects.requireNonNull(
                    Objects.requireNonNull(item.getProduct(), "product must not be null").getProductId(),
                    "product.product_id must be set"
            );

            final ReservationItem resItem = Objects.requireNonNull(
                    reservationIndex.get(productId),
                    "Missing reservation item for product_id " + productId
            );

            final double price = Objects.requireNonNull(
                    resItem.getPrice(),
                    "Missing snapshot price for product_id " + productId
            );

            final int amount = Objects.requireNonNull(item.getAmount(), "amount must not be null");
            if (amount <= 0) {
                throw new IllegalArgumentException("amount must be >= 1");
            }
            total += amount * price;
        }
        return total;
    }
}