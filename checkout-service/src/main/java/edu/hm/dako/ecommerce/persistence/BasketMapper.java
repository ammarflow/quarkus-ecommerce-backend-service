package edu.hm.dako.ecommerce.persistence;

import edu.hm.dako.model.Basket;
import edu.hm.dako.model.BasketItem;
import edu.hm.dako.model.Product;
import edu.hm.dako.payment.model.Transaction;
import edu.hm.dako.product.model.Reservation;
import edu.hm.dako.product.model.ReservationItem;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.*;

/**
 * Maps between API models (Basket/BasketItem/Product)
 * and JPA entities (BasketEntity/BasketItemEntity).
 */
@ApplicationScoped
public class BasketMapper {

    /**
     * Converts a Basket and its Reservation/Transaction into a BasketEntity.
     *
     * <p>
     * The method combines:
     * <ul>
     *   <li>amount and product_id from the incoming Basket</li>
     *   <li>price and product details from the Product Service Reservation</li>
     *   <li>payment and reservation identifiers</li>
     * </ul>
     * into a persistence-ready BasketEntity.
     * </p>
     *
     * @param basket      the incoming Basket from the Checkout API
     * @param userId      the authenticated user's UUID (taken from JWT)
     * @param reservation Reservation returned by the Product Service
     * @param transaction Transaction returned by the Payment Service (perhaps null)
     * @return constructed BasketEntity containing all item snapshots
     */
    public BasketEntity toBasketEntity(
            final Basket basket,
            final UUID userId,
            final Reservation reservation,
            final Transaction transaction) {

        Objects.requireNonNull(basket, "basket must not be null");
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(reservation, "reservation must not be null");

        final BasketEntity basketEntity = new BasketEntity();
        basketEntity.setUserId(userId);
        basketEntity.setReservationId(reservation.getReservationId());

        if (transaction != null) {
            basketEntity.setPaymentId(transaction.getTransactionId());
        }

        // Index reservation items by product_id for fast lookup
        final Map<UUID, ReservationItem> reservationIndex =
                buildReservationIndex(reservation);

        // Map basket items (amount + product_id) to BasketItemEntity
        final List<BasketItemEntity> basketItemEntities = new ArrayList<>();
        final List<BasketItem> basketItems = basket.getBasketItems();

        if (basketItems != null) {
            for (BasketItem basketItem : basketItems) {

                // validateBasket im CheckoutService stellt bereits sicher,
                // dass basketItem, product und product_id nicht null sind.
                final UUID productId = basketItem.getProduct().getProductId();
                final ReservationItem resItem = reservationIndex.get(productId);

                final BasketItemEntity itemEntity = new BasketItemEntity();
                itemEntity.setProductId(productId);
                itemEntity.setAmount(basketItem.getAmount());

                if (resItem != null) {
                    itemEntity.setName(resItem.getName());

                    final Double price = resItem.getPrice();
                    itemEntity.setPrice(price != null ? price : 0.0);

                    itemEntity.setShortDesc(resItem.getShortDescription());
                    itemEntity.setDescription(resItem.getDescription());
                    itemEntity.setProductType(resItem.getProductType());
                }

                basketItemEntities.add(itemEntity);
            }
        }

        basketEntity.setBasketItems(basketItemEntities);
        basketEntity.setTotalPrice(calculateTotalPrice(basketItemEntities));

        return basketEntity;
    }

    /**
     * Converts a persisted BasketEntity into an API Basket model.
     *
     * @param basketEntity stored BasketEntity from the database
     * @return Basket with all item and price snapshots
     */
    public Basket toBasket(final BasketEntity basketEntity) {
        Objects.requireNonNull(basketEntity, "basketEntity must not be null");

        final Basket basket = new Basket();
        basket.setBasketId(basketEntity.getBasketId());
        basket.setUserId(basketEntity.getUserId());
        basket.setReservationId(basketEntity.getReservationId());
        basket.setPaymentId(basketEntity.getPaymentId());
        basket.setTotalPrice(basketEntity.getTotalPrice());

        final List<BasketItemEntity> itemEntities = basketEntity.getBasketItems();
        final List<BasketItem> basketItems = new ArrayList<>();

        if (itemEntities != null) {
            for (BasketItemEntity itemEntity : itemEntities) {
                basketItems.add(toBasketItem(itemEntity));
            }
        }

        basket.setBasketItems(basketItems);
        return basket;
    }

    /**
     * Builds an index of ReservationItem by product identifier.
     *
     * <p>
     * This is used to enrich BasketItemEntity instances with price and
     * product information from the Product Service reservation.
     * </p>
     *
     * @param reservation Reservation returned by the Product Service
     * @return Map from productId to ReservationItem
     */
    private Map<UUID, ReservationItem> buildReservationIndex(final Reservation reservation) {
        final Map<UUID, ReservationItem> reservationIndex = new HashMap<>();

        for (ReservationItem resItem : reservation.getItems()) {
            reservationIndex.put(resItem.getProductId(), resItem);
        }

        return reservationIndex;
    }

    /**
     * Converts a single BasketItemEntity into a BasketItem API model.
     *
     * @param itemEntity stored BasketItemEntity
     * @return mapped BasketItem with embedded Product snapshot
     */
    private BasketItem toBasketItem(final BasketItemEntity itemEntity) {
        final BasketItem basketItem = new BasketItem();
        basketItem.setAmount(itemEntity.getAmount());

        final Product product = new Product();
        product.setProductId(itemEntity.getProductId());
        product.setName(itemEntity.getName());
        product.setPrice(itemEntity.getPrice());
        product.setShortDesc(itemEntity.getShortDesc());
        product.setDescription(itemEntity.getDescription());
        product.setProductType(itemEntity.getProductType());

        basketItem.setProduct(product);
        return basketItem;
    }

    /**
     * Calculates the total price snapshot as the sum of
     * {@code amount * price} for each BasketItemEntity.
     *
     * @param basketItemEntities list of BasketItemEntity, may be null or empty
     * @return total price as double
     */
    private double calculateTotalPrice(final List<BasketItemEntity> basketItemEntities) {
        if (basketItemEntities == null || basketItemEntities.isEmpty()) {
            return 0.0;
        }

        double total = 0.0;
        for (BasketItemEntity itemEntity : basketItemEntities) {
            total += itemEntity.getAmount() * itemEntity.getPrice();
        }
        return total;
    }
}