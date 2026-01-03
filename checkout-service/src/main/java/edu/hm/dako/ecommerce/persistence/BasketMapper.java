package edu.hm.dako.ecommerce.persistence;

import edu.hm.dako.model.Basket;
import edu.hm.dako.model.BasketItem;
import edu.hm.dako.model.Product;
import edu.hm.dako.product.model.Reservation;
import edu.hm.dako.product.model.ReservationItem;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.*;

/**
 * Maps between API models (Basket, BasketItem, Product) and JPA entities (BasketEntity, BasketItemEntity).
 */
@ApplicationScoped
public class BasketMapper {

    /**
     * Creates a persistent {@link BasketEntity} from a basket request and a reservation snapshot.
     *
     * <p>Quantity (amount) comes from the basket request. Snapshot fields (name/price/desc/type)
     * come from the reservation.</p>
     *
     * @param basket      basket request payload
     * @param userId      authenticated user id
     * @param reservation reservation snapshot from Product Service
     * @return new {@link BasketEntity} without reservationId/paymentId/totalPrice
     * @throws NullPointerException     if any argument is null
     * @throws IllegalArgumentException if basket payload is invalid
     * @throws IllegalStateException    if reservation snapshot is invalid/inconsistent
     */
    public BasketEntity toBasketEntity(final Basket basket,
                                       final UUID userId,
                                       final Reservation reservation) {

        Objects.requireNonNull(basket, "basket must not be null");
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(reservation, "reservation must not be null");

        final List<BasketItem> basketItems = requireBasketItems(basket);
        final Map<UUID, ReservationItem> reservationIndex = buildReservationIndex(reservation);

        final BasketEntity basketEntity = new BasketEntity();
        basketEntity.setBasketId(UUID.randomUUID());
        basketEntity.setUserId(userId);

        final List<BasketItemEntity> itemEntities = new ArrayList<>(basketItems.size());
        for (BasketItem basketItem : basketItems) {
            final UUID productId = requireProductId(basketItem);
            final int amount = requireAmount(basketItem);

            final ReservationItem resItem = requireReservationItem(reservationIndex, productId);

            final String name = requireSnapshotName(resItem, productId);
            final double price = requireSnapshotPrice(resItem, productId);

            itemEntities.add(toBasketItemEntity(productId, amount, resItem, name, price));
        }

        basketEntity.setBasketItems(itemEntities);
        return basketEntity;
    }

    /**
     * Converts a persisted {@link BasketEntity} into the API model {@link Basket}.
     *
     * @param basketEntity stored basket entity
     * @return mapped basket model
     * @throws NullPointerException if basketEntity is null
     */
    public Basket toBasket(final BasketEntity basketEntity) {
        Objects.requireNonNull(basketEntity, "basketEntity must not be null");

        final Basket basket = new Basket();
        basket.setBasketId(basketEntity.getBasketId());
        basket.setUserId(basketEntity.getUserId());
        basket.setTotalPrice(basketEntity.getTotalPrice());
        basket.setPaymentId(basketEntity.getPaymentId());
        basket.setReservationId(basketEntity.getReservationId());
        basket.setBasketItems(toBasketItems(basketEntity.getBasketItems()));
        return basket;
    }

    /**
     * Calculates the total amount using basket quantities and reservation price snapshots.
     *
     * @param basket      basket request payload
     * @param reservation reservation snapshot from Product Service
     * @return total = sum(amount * snapshotPrice)
     * @throws NullPointerException     if any argument is null
     * @throws IllegalArgumentException if basket payload is invalid
     * @throws IllegalStateException    if reservation snapshot is invalid/inconsistent
     */
    public double calculateTotalAmountFromReservation(final Basket basket,
                                                      final Reservation reservation) {

        Objects.requireNonNull(basket, "basket must not be null");
        Objects.requireNonNull(reservation, "reservation must not be null");

        final List<BasketItem> basketItems = requireBasketItems(basket);
        final Map<UUID, ReservationItem> reservationIndex = buildReservationIndex(reservation);

        double total = 0.0;
        for (BasketItem basketItem : basketItems) {
            final UUID productId = requireProductId(basketItem);
            final int amount = requireAmount(basketItem);

            final ReservationItem resItem = requireReservationItem(reservationIndex, productId);
            final double price = requireSnapshotPrice(resItem, productId);

            total += amount * price;
        }

        return total;
    }

    /**
     * Validates that the reservation snapshot contains all fields required for persistence/pricing.
     *
     * @param basket      basket request payload
     * @param reservation reservation snapshot from Product Service
     * @throws NullPointerException     if any argument is null
     * @throws IllegalArgumentException if basket payload is invalid
     * @throws IllegalStateException    if reservation snapshot is invalid/inconsistent
     */
    public void validateReservationSnapshot(final Basket basket,
                                            final Reservation reservation) {

        Objects.requireNonNull(basket, "basket must not be null");
        Objects.requireNonNull(reservation, "reservation must not be null");

        final List<BasketItem> basketItems = requireBasketItems(basket);
        final Map<UUID, ReservationItem> reservationIndex = buildReservationIndex(reservation);

        for (BasketItem basketItem : basketItems) {
            final UUID productId = requireProductId(basketItem);
            final ReservationItem resItem = requireReservationItem(reservationIndex, productId);

            requireSnapshotName(resItem, productId);
            requireSnapshotPrice(resItem, productId);
        }
    }

    /**
     * Returns basket items and ensures: not null, not empty, no null entries, no duplicate product ids.
     *
     * @param basket basket request payload
     * @return validated list of basket items
     * @throws IllegalArgumentException if validation fails
     */
    private List<BasketItem> requireBasketItems(final Basket basket) {
        final List<BasketItem> items = Objects.requireNonNull(basket.getBasketItems(),
                "basket_items must not be null");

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
     * Extracts and validates amount from a basket item.
     *
     * @param item basket item
     * @return amount as primitive int (>= 1)
     * @throws IllegalArgumentException if amount is missing or <= 0
     */
    private int requireAmount(final BasketItem item) {
        if (item.getAmount() == null || item.getAmount() <= 0) {
            throw new IllegalArgumentException("amount must be >= 1");
        }
        return item.getAmount();
    }

    /**
     * Looks up a reservation item for the given product id.
     *
     * @param reservationIndex reservation index by product id
     * @param productId        product id
     * @return reservation item for the product
     * @throws IllegalStateException if no item exists for the product id
     */
    private ReservationItem requireReservationItem(final Map<UUID, ReservationItem> reservationIndex,
                                                   final UUID productId) {
        final ReservationItem resItem = reservationIndex.get(productId);
        if (resItem == null) {
            throw new IllegalStateException("Missing reservation item for product_id " + productId);
        }
        return resItem;
    }

    /**
     * Ensures a non-blank snapshot name is present.
     *
     * @param resItem   reservation item
     * @param productId product id (for error messages)
     * @return snapshot name
     * @throws IllegalStateException if missing/blank
     */
    private String requireSnapshotName(final ReservationItem resItem, final UUID productId) {
        final String name = resItem.getName();
        if (name == null || name.isBlank()) {
            throw new IllegalStateException("Missing snapshot name for product_id " + productId);
        }
        return name;
    }

    /**
     * Ensures a snapshot price is present.
     *
     * @param resItem   reservation item
     * @param productId product id (for error messages)
     * @return snapshot price as primitive double
     * @throws IllegalStateException if missing
     */
    private double requireSnapshotPrice(final ReservationItem resItem, final UUID productId) {
        final Double price = resItem.getPrice();
        if (price == null) {
            throw new IllegalStateException("Missing snapshot price for product_id " + productId);
        }
        return price;
    }

    /**
     * Creates a {@link BasketItemEntity} from validated request data and snapshot fields.
     *
     * @param productId product id
     * @param amount    quantity
     * @param resItem   reservation snapshot item
     * @param name      validated snapshot name
     * @param price     validated snapshot price
     * @return mapped basket item entity
     */
    private BasketItemEntity toBasketItemEntity(final UUID productId,
                                                final int amount,
                                                final ReservationItem resItem,
                                                final String name,
                                                final double price) {

        final BasketItemEntity entity = new BasketItemEntity();
        entity.setBasketItemId(UUID.randomUUID());
        entity.setProductId(productId);
        entity.setAmount(amount);

        entity.setName(name);
        entity.setPrice(price);

        entity.setShortDesc(resItem.getShortDescription());
        entity.setDescription(resItem.getDescription());
        entity.setProductType(resItem.getProductType());

        return entity;
    }

    /**
     * Converts basket item entities to API basket items.
     *
     * @param entities list of stored basket item entities (perhaps null)
     * @return mapped basket items (never null)
     */
    private List<BasketItem> toBasketItems(final List<BasketItemEntity> entities) {
        final List<BasketItem> basketItems = new ArrayList<>();
        if (entities == null || entities.isEmpty()) {
            return basketItems;
        }

        for (BasketItemEntity entity : entities) {
            if (entity != null) {
                basketItems.add(toBasketItem(entity));
            }
        }
        return basketItems;
    }

    /**
     * Converts a single {@link BasketItemEntity} into a {@link BasketItem} including an embedded {@link Product}.
     *
     * @param entity stored basket item entity
     * @return mapped basket item
     */
    private BasketItem toBasketItem(final BasketItemEntity entity) {
        final BasketItem basketItem = new BasketItem();
        basketItem.setBasketItemId(entity.getBasketItemId());
        basketItem.setAmount(entity.getAmount());

        final Product product = new Product();
        product.setProductId(entity.getProductId());
        product.setName(entity.getName());
        product.setPrice(entity.getPrice());
        product.setShortDesc(entity.getShortDesc());
        product.setDescription(entity.getDescription());
        product.setProductType(entity.getProductType());

        basketItem.setProduct(product);
        return basketItem;
    }

    /**
     * Builds an index of reservation items by product id.
     *
     * @param reservation reservation snapshot
     * @return map from product id to reservation item
     * @throws IllegalStateException if items are missing/empty, contain null entries or duplicate product ids
     */
    private Map<UUID, ReservationItem> buildReservationIndex(final Reservation reservation) {
        Objects.requireNonNull(reservation, "reservation must not be null");

        final List<ReservationItem> items = Objects.requireNonNull(reservation.getItems(),
                "reservation.items must not be null");

        if (items.isEmpty()) {
            throw new IllegalStateException("reservation.items must not be empty");
        }

        final Map<UUID, ReservationItem> index = new HashMap<>(items.size());
        for (ReservationItem item : items) {
            if (item == null) {
                throw new IllegalStateException("reservation.items must not contain null entries");
            }

            final UUID productId = Objects.requireNonNull(item.getProductId(),
                    "reservation item product_id must not be null");

            if (index.put(productId, item) != null) {
                throw new IllegalStateException("reservation contains duplicate product_id " + productId);
            }
        }

        return index;
    }
}