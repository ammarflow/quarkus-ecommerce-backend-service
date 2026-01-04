package edu.hm.dako.ecommerce.persistence;

import edu.hm.dako.model.Basket;
import edu.hm.dako.model.BasketItem;
import edu.hm.dako.model.Product;
import edu.hm.dako.product.model.ReservationItem;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.*;

/**
 * Maps between API models (Basket, BasketItem, Product) and JPA entities (BasketEntity, BasketItemEntity).
 *
 * <p>This mapper performs mapping only. Snapshot validation and pricing are handled elsewhere.</p>
 */
@ApplicationScoped
public class BasketMapper {

    /**
     * Creates a new {@link BasketEntity} from a basket request using reservation snapshot data.
     *
     * @param basket           basket request payload
     * @param userId           authenticated user id
     * @param reservationIndex reservation items indexed by product id
     * @return new BasketEntity without reservationId/paymentId/totalPrice
     * @throws NullPointerException  if any argument is null
     * @throws IllegalStateException if a product id is missing in the reservationIndex
     */
    public BasketEntity toBasketEntity(final Basket basket,
                                       final UUID userId,
                                       final Map<UUID, ReservationItem> reservationIndex) {

        Objects.requireNonNull(basket, "basket must not be null");
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(reservationIndex, "reservationIndex must not be null");

        final BasketEntity basketEntity = new BasketEntity();
        basketEntity.setBasketId(UUID.randomUUID());
        basketEntity.setUserId(userId);

        final List<BasketItemEntity> itemEntities = new ArrayList<>();

        final List<BasketItem> basketItems = Objects.requireNonNull(
                basket.getBasketItems(),
                "basket_items must not be null"
        );

        for (BasketItem basketItem : basketItems) {
            itemEntities.add(toBasketItemEntity(
                    Objects.requireNonNull(basketItem, "basket_items must not contain null entries"),
                    reservationIndex
            ));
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
     * Creates a {@link BasketItemEntity} from a request item and snapshot fields.
     *
     * @param basketItem       basket item from request
     * @param reservationIndex reservation items indexed by product id
     * @return mapped basket item entity
     * @throws IllegalStateException if a product id is missing in the reservationIndex
     */
    private BasketItemEntity toBasketItemEntity(final BasketItem basketItem,
                                                final Map<UUID, ReservationItem> reservationIndex) {

        final UUID productId = Objects.requireNonNull(
                Objects.requireNonNull(basketItem.getProduct(), "product must not be null").getProductId(),
                "product.product_id must be set"
        );

        final ReservationItem resItem = Objects.requireNonNull(
                reservationIndex.get(productId),
                "Missing reservation item for product_id " + productId
        );

        final BasketItemEntity entity = new BasketItemEntity();
        entity.setBasketItemId(UUID.randomUUID());
        entity.setProductId(productId);

        final int amount = Objects.requireNonNull(basketItem.getAmount(), "amount must not be null");
        if (amount <= 0) {
            throw new IllegalArgumentException("amount must be >= 1");
        }
        entity.setAmount(amount);

        entity.setName(Objects.requireNonNull(resItem.getName(),
                "Missing snapshot name for product_id " + productId));
        
        final double price = Objects.requireNonNull(resItem.getPrice(),
                "Missing snapshot price for product_id " + productId
        );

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
}