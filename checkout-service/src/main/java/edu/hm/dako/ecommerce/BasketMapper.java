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

        return basketEntity;
    }

    /**
     * Overloaded method to also accept Reservation and Transaction
     * for mocking Phase 2 behavior.
     *
     * @param basket      the incoming Basket
     * @param userId      the authenticated user's UUID
     * @param reservation mocked Reservation object
     * @param transaction mocked Transaction object
     * @return BasketEntity with IDs set
     */
    public BasketEntity toBasketEntity(final Basket basket, final UUID userId,
                                       final edu.hm.dako.product.model.Reservation reservation,
                                       final edu.hm.dako.payment.model.Transaction transaction) {

        BasketEntity basketEntity = toBasketEntity(basket, userId);

        basketEntity.setReservationId(reservation.getReservationId());
        basketEntity.setPaymentId(transaction.getTransactionId());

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

    private List<BasketItemEntity> toBasketItemEntityList(final List<BasketItem> basketItems,
                                                          final BasketEntity basketEntityParent) {
        Objects.requireNonNull(basketItems, "basketItems must not be null");

        final List<BasketItemEntity> basketItemEntityList = new ArrayList<>(basketItems.size());
        for (BasketItem basketItem : basketItems) {
            basketItemEntityList.add(toBasketItemEntity(basketItem, basketEntityParent));
        }
        return basketItemEntityList;
    }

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

    private double calculateTotalPrice(final List<BasketItemEntity> basketItemEntities) {
        Objects.requireNonNull(basketItemEntities, "basketItemEntities must not be null");

        double total = 0.0;
        for (BasketItemEntity item : basketItemEntities) {
            total += item.getAmount() * item.getPrice();
        }
        return total;
    }
}