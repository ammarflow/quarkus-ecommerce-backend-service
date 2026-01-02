package edu.hm.dako.ecommerce.persistence;

import edu.hm.dako.model.Basket;
import edu.hm.dako.model.BasketItem;
import edu.hm.dako.model.Product;
import edu.hm.dako.product.model.Reservation;
import edu.hm.dako.product.model.ReservationItem;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.*;

/**
 * Maps between API models (Basket, BasketItem, Product)
 * and JPA entities (BasketEntity, BasketItemEntity).
 */
@ApplicationScoped
public class BasketMapper {

    /**
     * Creates a persistent BasketEntity from a Basket and its Reservation snapshot.
     *
     * <p>Snapshot fields (name, price, descriptions, product_type) are taken from the Reservation.
     * The quantity (amount) always comes from the Basket request.</p>
     *
     * @param basket      incoming Basket from the Checkout API
     * @param userId      authenticated user id (from JWT)
     * @param reservation Reservation returned by the Product Service
     * @return BasketEntity without reservationId/paymentId/totalPrice
     */
    public BasketEntity toBasketEntity(final Basket basket,
                                       final UUID userId,
                                       final Reservation reservation) {

        Objects.requireNonNull(basket, "basket must not be null");
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(reservation, "reservation must not be null");

        BasketEntity basketEntity = new BasketEntity();
        basketEntity.setBasketId(UUID.randomUUID());
        basketEntity.setUserId(userId);

        final Map<UUID, ReservationItem> reservationIndex = buildReservationIndex(reservation);

        final List<BasketItemEntity> itemEntities = new ArrayList<>();
        for (BasketItem basketItem : safeItems(basket)) {
            final UUID productId = basketItem.getProduct().getProductId();

            final ReservationItem resItem = requireReservationItem(reservationIndex, productId);
            validateSnapshotFields(resItem, productId);

            itemEntities.add(toBasketItemEntity(basketItem, resItem, productId));
        }

        basketEntity.setBasketItems(itemEntities);
        return basketEntity;
    }

    private ReservationItem requireReservationItem(final Map<UUID, ReservationItem> reservationIndex,
                                                   final UUID productId) {
        final ReservationItem resItem = reservationIndex.get(productId);
        if (resItem == null) {
            throw new IllegalStateException("No ReservationItem found for product_id " + productId);
        }
        return resItem;
    }

    private void validateSnapshotFields(final ReservationItem resItem, final UUID productId) {
        if (resItem.getName() == null || resItem.getPrice() == null) {
            throw new IllegalStateException("Reservation snapshot missing name/price for product_id " + productId);
        }
    }

    private BasketItemEntity toBasketItemEntity(final BasketItem basketItem,
                                                final ReservationItem resItem,
                                                final UUID productId) {
        BasketItemEntity entity = new BasketItemEntity();
        entity.setBasketItemId(UUID.randomUUID());
        entity.setProductId(productId);
        entity.setAmount(basketItem.getAmount());

        entity.setName(resItem.getName());

        final Double price = resItem.getPrice();
        if (price == null) {
            throw new IllegalStateException("Reservation snapshot missing price for product_id " + productId);
        }
        entity.setPrice(price);

        entity.setShortDesc(resItem.getShortDescription());
        entity.setDescription(resItem.getDescription());
        entity.setProductType(resItem.getProductType());

        return entity;
    }

    /**
     * Converts a BasketEntity into the API model Basket.
     *
     * @param basketEntity stored BasketEntity
     * @return mapped Basket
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
     * Calculates the total amount using Basket quantities and Reservation price snapshots.
     *
     * @param basket      incoming Basket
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
            final Double price = resItem.getPrice();
            if (price == null) {
                throw new IllegalStateException("Missing price snapshot for product_id " + productId);
            }
            total += basketItem.getAmount() * price;
        }

        return total;
    }

    /**
     * Verifies that all snapshot fields required for persistence are present.
     *
     * @param basket      Basket request
     * @param reservation Reservation response
     */
    public void validateReservationSnapshot(final Basket basket,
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
                throw new IllegalStateException(
                        "Missing snapshot name/price for product_id " + productId);
            }
        }
    }

    /**
     * Returns a cleaned list of BasketItems with non-null Product and productId.
     *
     * @param basket Basket request
     * @return cleaned list of BasketItems (never {@code null})
     */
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

    /**
     * Converts a list of BasketItemEntity objects into BasketItem models.
     *
     * @param entities stored BasketItemEntity list
     * @return list of mapped BasketItems
     */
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
     * Converts a single BasketItemEntity into a BasketItem with an embedded Product.
     *
     * @param basketItemEntity stored BasketItemEntity
     * @return mapped BasketItem
     */
    private BasketItem toBasketItem(final BasketItemEntity basketItemEntity) {
        BasketItem basketItem = new BasketItem();
        basketItem.setBasketItemId(basketItemEntity.getBasketItemId());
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

        final List<ReservationItem> items = reservation.getItems(); // laut Generator non-null
        if (items.isEmpty()) {
            throw new IllegalStateException("reservation.items must not be empty");
        }

        final Map<UUID, ReservationItem> index = new HashMap<>();

        for (ReservationItem item : items) {
            if (item == null) {
                continue;
            }
            index.put(item.getProductId(), item);
        }

        if (index.isEmpty()) {
            throw new IllegalStateException("reservation.items contained no valid product_ids");
        }

        return index;
    }
}