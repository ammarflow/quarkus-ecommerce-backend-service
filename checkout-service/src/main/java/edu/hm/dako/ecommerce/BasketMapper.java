package edu.hm.dako.ecommerce;

import edu.hm.dako.model.Basket;
import edu.hm.dako.model.BasketItem;
import edu.hm.dako.model.Product;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.*;

/**
 * Converts between OpenAPI models (Basket/BasketItem/Product)
 * and JPA entities (BasketEntity/BasketItemEntity).
 */
@ApplicationScoped
public class BasketMapper {

    /**
     * Converts a Basket into a persistence BasketEntity.
     *
     * @param basket the incoming Basket
     * @param userId the authenticated user's UUID
     * @return a constructed BasketEntity with all item snapshots
     */
    public BasketEntity toBasketEntity(final Basket basket, final UUID userId) {
        Objects.requireNonNull(basket, "basket must not be null");
        Objects.requireNonNull(userId, "userId must not be null");

        final BasketEntity basketEntity = new BasketEntity();
        basketEntity.setUserId(userId);

        final List<BasketItemEntity> basketItemEntities = toBasketItemEntityList(basket.getBasketItems(), basketEntity);
        basketEntity.setItems(basketItemEntities);

        basketEntity.setTotalPrice(calculateTotalPrice(basketItemEntities));

        basketEntity.setPaymentId(UUID.randomUUID());      // Phase 3: paymentId vom Payment Service
        basketEntity.setReservationId(UUID.randomUUID());  // Phase 3: reservationId vom Product Service

        return basketEntity;
    }

    /**
     * Converts a persistence BasketEntity into a Basket.
     *
     * @param basketEntity the stored BasketEntity
     * @return Basket with all associated items
     */
    public Basket toBasket(final BasketEntity basketEntity) {
        Objects.requireNonNull(basketEntity, "basketEntity must not be null");

        final Basket basket = new Basket();
        basket.setBasketId(basketEntity.getBasketId());
        basket.setUserId(basketEntity.getUserId());
        basket.setTotalPrice(basketEntity.getTotalPrice());
        basket.setPaymentId(basketEntity.getPaymentId());
        basket.setReservationId(basketEntity.getReservationId());
        basket.setBasketItems(toBasketItems(basketEntity.getItems()));

        return basket;
    }

    /**
     * Converts a single BasketItem into a BasketItemEntity.
     *
     * @param basketItem         the BasketItem to convert (must not be null)
     * @param basketEntityParent the parent BasketEntity this item belongs to
     * @return the created BasketItemEntity
     */
    private BasketItemEntity toBasketItemEntity(final BasketItem basketItem, final BasketEntity basketEntityParent) {
        Objects.requireNonNull(basketItem, "basketItem must not be null");

        final Product product = Objects.requireNonNull(basketItem.getProduct(), "product must not be null");

        final BasketItemEntity basketItemEntity = new BasketItemEntity();
        basketItemEntity.setProductId(product.getProductId());
        basketItemEntity.setAmount(basketItem.getAmount());
        basketItemEntity.setName(product.getName());
        basketItemEntity.setPrice(product.getPrice());
        basketItemEntity.setShortDesc(product.getShortDesc());
        basketItemEntity.setDescription(product.getDescription());
        basketItemEntity.setProductType(product.getProductType());
        basketItemEntity.setBasket(basketEntityParent);

        return basketItemEntity;
    }

    /**
     * Converts a list of BasketItem into a list of BasketItemEntity.
     *
     * @param basketItems        list of BasketItem (must not be null)
     * @param basketEntityParent the parent BasketEntity to which basket items belong
     * @return list of BasketItemEntity
     */
    private List<BasketItemEntity> toBasketItemEntityList(final List<BasketItem> basketItems,
                                                          final BasketEntity basketEntityParent) {
        Objects.requireNonNull(basketItems, "basketItems must not be null");

        final List<BasketItemEntity> basketItemEntityList = new ArrayList<>(basketItems.size());

        for (BasketItem basketItem : basketItems) {
            basketItemEntityList.add(toBasketItemEntity(basketItem, basketEntityParent));
        }
        return basketItemEntityList;
    }

    /**
     * Converts persistence BasketItemEntities into BasketItems.
     *
     * @param basketItemEntities stored BasketItemEntities
     * @return list of BasketItem
     */
    private List<BasketItem> toBasketItems(final List<BasketItemEntity> basketItemEntities) {
        if (basketItemEntities == null || basketItemEntities.isEmpty()) {
            return Collections.emptyList();
        }

        final List<BasketItem> basketItems = new ArrayList<>(basketItemEntities.size());
        for (BasketItemEntity basketItemEntity : basketItemEntities) {
            basketItems.add(toBasketItem(basketItemEntity));
        }
        return basketItems;
    }

    /**
     * Converts a single BasketItemEntity into a BasketItem.
     *
     * @param basketItemEntity stored BasketItemEntity
     * @return converted BasketItem
     */
    private BasketItem toBasketItem(final BasketItemEntity basketItemEntity) {
        final BasketItem basketItem = new BasketItem();
        basketItem.setAmount(basketItemEntity.getAmount());

        final Product product = new Product();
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
     * Calculates the total price of all items in a basket.
     *
     * @param basketItemEntities list of BasketItemEntity (must not be null)
     * @return sum of amount * price for every item
     */
    private double calculateTotalPrice(final List<BasketItemEntity> basketItemEntities) {
        Objects.requireNonNull(basketItemEntities, "basketItemEntities must not be null");

        double total = 0.0;
        for (BasketItemEntity item : basketItemEntities) {
            total += item.getAmount() * item.getPrice();
        }
        return total;
    }
}