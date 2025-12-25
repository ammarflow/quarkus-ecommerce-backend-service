package edu.hm.dako.ecommerce.persistence;

import edu.hm.dako.model.Basket;
import edu.hm.dako.model.BasketItem;
import edu.hm.dako.model.Product;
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
     * Converts a Basket plus Reservation into a persistence BasketEntity.
     *
     * <p>
     * Snapshot fields (name, price, descriptions, product_type) are taken from the Reservation.
     * The quantity (amount) always comes from the Basket request.
     * </p>
     *
     * @param basket      incoming Basket from the Checkout API
     * @param userId      authenticated user's UUID (from JWT)
     * @param reservation Reservation returned by the Product Service
     * @return a populated BasketEntity (reservationId/paymentId are NOT set here)
     */
    public BasketEntity toBasketEntity(final Basket basket,
                                       final UUID userId,
                                       final Reservation reservation) {

        Objects.requireNonNull(basket, "basket must not be null");
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(reservation, "reservation must not be null");

        BasketEntity basketEntity = new BasketEntity();
        basketEntity.setUserId(userId);

        Map<UUID, ReservationItem> reservationIndex = buildReservationIndex(reservation);

        List<BasketItemEntity> itemEntities = new ArrayList<>();
        List<BasketItem> basketItems = basket.getBasketItems();

        if (basketItems != null) {
            for (BasketItem basketItem : basketItems) {

                if (basketItem == null
                        || basketItem.getProduct() == null
                        || basketItem.getProduct().getProductId() == null) {
                    // validateBasket() im CheckoutService sollte das bereits verhindern
                    continue;
                }

                UUID productId = basketItem.getProduct().getProductId();
                ReservationItem resItem = reservationIndex.get(productId);

                if (resItem == null) {
                    throw new IllegalStateException("No ReservationItem found for product_id " + productId);
                }

                // Snapshot-Felder müssen existieren, sonst kann Persistierung später scheitern
                if (resItem.getName() == null || resItem.getPrice() == null) {
                    throw new IllegalStateException("Reservation snapshot missing name/price for product_id " + productId);
                }

                BasketItemEntity entityItem = new BasketItemEntity();
                entityItem.setProductId(productId);
                entityItem.setAmount(basketItem.getAmount());

                entityItem.setName(resItem.getName());
                entityItem.setPrice(resItem.getPrice());
                entityItem.setShortDesc(resItem.getShortDescription());
                entityItem.setDescription(resItem.getDescription());
                entityItem.setProductType(resItem.getProductType());

                entityItem.setBasket(basketEntity);
                itemEntities.add(entityItem);
            }
        }

        basketEntity.setBasketItems(itemEntities);

        double total = 0.0;
        for (BasketItemEntity item : itemEntities) {
            total += item.getAmount() * item.getPrice();
        }
        basketEntity.setTotalPrice(total);

        return basketEntity;
    }

    /**
     * Converts a persistence BasketEntity into an API Basket.
     *
     * @param basketEntity stored BasketEntity
     * @return mapped Basket model
     */
    public Basket toBasket(final BasketEntity basketEntity) {

        Objects.requireNonNull(basketEntity, "basketEntity must not be null");

        Basket basket = new Basket();
        basket.setBasketId(basketEntity.getBasketId());
        basket.setUserId(basketEntity.getUserId());
        basket.setTotalPrice(basketEntity.getTotalPrice());
        basket.setPaymentId(basketEntity.getPaymentId());
        basket.setReservationId(basketEntity.getReservationId());
        basket.setBasketItems(toBasketItems(basketEntity.getBasketItems()));

        return basket;
    }

    /**
     * Calculates the total amount based on Basket + Reservation snapshot prices.
     *
     * @param basket      incoming Basket from the client
     * @param reservation Reservation returned by the Product Service
     * @return sum of amount * price over all items
     */
    public double calculateTotalAmountFromReservation(final Basket basket,
                                                      final Reservation reservation) {

        Objects.requireNonNull(basket, "basket must not be null");
        Objects.requireNonNull(reservation, "reservation must not be null");

        Map<UUID, ReservationItem> reservationIndex = buildReservationIndex(reservation);

        double total = 0.0;
        for (BasketItem basketItem : safeItems(basket)) {

            UUID productId = basketItem.getProduct().getProductId();
            ReservationItem resItem = reservationIndex.get(productId);

            if (resItem == null) {
                throw new IllegalStateException("Missing reservation item for product_id " + productId);
            }
            if (resItem.getPrice() == null) {
                throw new IllegalStateException("Missing price snapshot for product_id " + productId);
            }

            total += basketItem.getAmount() * resItem.getPrice();
        }

        return total;
    }

    /**
     * Ensures Reservation snapshot fields needed for persistence exist.
     *
     * @param basket      basket request
     * @param reservation reservation response
     */
    public void assertReservationSnapshotComplete(final Basket basket,
                                                  final Reservation reservation) {

        Objects.requireNonNull(basket, "basket must not be null");
        Objects.requireNonNull(reservation, "reservation must not be null");

        Map<UUID, ReservationItem> reservationIndex = buildReservationIndex(reservation);

        for (BasketItem basketItem : safeItems(basket)) {
            UUID productId = basketItem.getProduct().getProductId();
            ReservationItem resItem = reservationIndex.get(productId);

            if (resItem == null) {
                throw new IllegalStateException("Missing reservation item for product_id " + productId);
            }
            if (resItem.getName() == null || resItem.getPrice() == null) {
                throw new IllegalStateException("Missing snapshot name/price for product_id " + productId);
            }
        }
    }

    private List<BasketItem> safeItems(final Basket basket) {
        List<BasketItem> items = basket.getBasketItems();
        if (items == null) {
            return Collections.emptyList();
        }

        List<BasketItem> cleaned = new ArrayList<>();
        for (BasketItem item : items) {
            if (item == null || item.getProduct() == null || item.getProduct().getProductId() == null) {
                continue;
            }
            cleaned.add(item);
        }
        return cleaned;
    }

    private List<BasketItem> toBasketItems(final List<BasketItemEntity> entities) {
        List<BasketItem> basketItems = new ArrayList<>();
        if (entities == null) {
            return basketItems;
        }

        for (BasketItemEntity entity : entities) {
            if (entity == null) {
                continue;
            }
            basketItems.add(toBasketItem(entity));
        }
        return basketItems;
    }

    /**
     * Converts a single BasketItemEntity into a BasketItem.
     *
     * @param basketItemEntity stored BasketItemEntity
     * @return mapped BasketItem with embedded Product
     */
    private BasketItem toBasketItem(final BasketItemEntity basketItemEntity) {
        BasketItem basketItem = new BasketItem();
        basketItem.setAmount(basketItemEntity.getAmount());

        Product product = new Product();
        product.setProductId(basketItemEntity.getProductId());
        product.setName(basketItemEntity.getName());
        product.setPrice(basketItemEntity.getPrice());
        product.setShortDesc(basketItemEntity.getShortDesc());
        product.setDescription(basketItemEntity.getDescription());
        product.setProductType(basketItemEntity.getProductType());

        basketItem.setProduct(product);
        return basketItem;
    }

    /**
     * Builds an index of ReservationItems by product_id for efficient lookups.
     *
     * @param reservation Reservation returned by the Product Service
     * @return map from product_id to ReservationItem
     */
    private Map<UUID, ReservationItem> buildReservationIndex(final Reservation reservation) {
        Objects.requireNonNull(reservation, "reservation must not be null");

        Map<UUID, ReservationItem> index = new HashMap<>();

        // OpenAPI-generated models typically return a non-null list here.
        for (ReservationItem item : reservation.getItems()) {
            if (item == null) {
                continue;
            }
            index.put(item.getProductId(), item);
        }

        return index;
    }
}