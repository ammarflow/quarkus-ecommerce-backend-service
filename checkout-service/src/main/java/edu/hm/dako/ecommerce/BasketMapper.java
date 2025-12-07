package edu.hm.dako.ecommerce;

import edu.hm.dako.model.Basket;
import edu.hm.dako.model.BasketItem;
import edu.hm.dako.model.Product;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.*;

/**
 * Converts between OpenAPI models (Basket/BasketItem/Product)
 * and JPA entities (BasketEntity/BasketItemEntity).
 * No additional DTO layer is used — the OpenAPI models act as DTOs.
 */
@ApplicationScoped
public class BasketMapper {

    /**
     * Converts an API Basket model into a persistence BasketEntity.
     *
     * @param basketDto the incoming Basket API model
     * @param userId    the authenticated user's UUID
     * @return a constructed BasketEntity with all item snapshots
     */
    public BasketEntity toEntity(final Basket basketDto, final UUID userId) {
        Objects.requireNonNull(basketDto, "basketDto must not be null");
        Objects.requireNonNull(userId, "userId must not be null");

        BasketEntity entity = new BasketEntity();
        entity.setUserId(userId);

        List<BasketItemEntity> items = toItemEntities(basketDto.getBasketItems(), entity);
        entity.setItems(items);

        entity.setTotalPrice(calculateTotalPrice(items));

        entity.setPaymentId(UUID.randomUUID());
        entity.setReservationId(UUID.randomUUID());

        return entity;
    }

    /**
     * Converts a persistence BasketEntity into the API Basket model.
     *
     * @param entity the stored BasketEntity
     * @return API Basket model with all associated items
     */
    public Basket toDto(final BasketEntity entity) {
        Objects.requireNonNull(entity, "entity must not be null");

        Basket basket = new Basket();
        basket.setBasketId(entity.getBasketId());
        basket.setUserId(entity.getUserId());
        basket.setTotalPrice(entity.getTotalPrice());
        basket.setPaymentId(entity.getPaymentId());
        basket.setReservationId(entity.getReservationId());
        basket.setBasketItems(toItemDtoList(entity.getItems()));

        return basket;
    }

    /**
     * Converts API BasketItems into persistence BasketItemEntities.
     *
     * @param items  list of API BasketItem models
     * @param parent the parent BasketEntity to which items belong
     * @return list of BasketItemEntities
     */
    private List<BasketItemEntity> toItemEntities(List<BasketItem> items, BasketEntity parent) {
        if (items == null || items.isEmpty()) {
            return new ArrayList<>();
        }

        List<BasketItemEntity> result = new ArrayList<>();

        for (BasketItem item : items) {
            if (item == null || item.getProduct() == null) {
                continue;
            }

            BasketItemEntity e = new BasketItemEntity();
            e.setProductId(item.getProduct().getProductId());
            e.setAmount(item.getAmount());
            e.setName(item.getProduct().getName());
            e.setPrice(item.getProduct().getPrice());
            e.setShortDesc(item.getProduct().getShortDesc());
            e.setDescription(item.getProduct().getDescription());
            e.setProductType(item.getProduct().getProductType());
            e.setBasket(parent);

            result.add(e);
        }
        return result;
    }

    /**
     * Converts persistence BasketItemEntities into API BasketItems.
     *
     * @param entities stored BasketItemEntities
     * @return list of API BasketItem models
     */
    private List<BasketItem> toItemDtoList(final List<BasketItemEntity> entities) {
        if (entities == null || entities.isEmpty()) {
            return Collections.emptyList();
        }

        List<BasketItem> result = new ArrayList<>();
        for (BasketItemEntity e : entities) {
            result.add(toItemDto(e));
        }
        return result;
    }

    /**
     * Converts a single BasketItemEntity into an API BasketItem model.
     *
     * @param entity stored BasketItemEntity
     * @return converted BasketItem API model
     */
    private BasketItem toItemDto(final BasketItemEntity entity) {
        BasketItem item = new BasketItem();
        item.setAmount(entity.getAmount());

        Product product = new Product();
        product.setProductId(entity.getProductId());
        product.setName(entity.getName());
        product.setPrice(entity.getPrice());
        product.setShortDesc(entity.getShortDesc());
        product.setDescription(entity.getDescription());
        product.setProductType(entity.getProductType());

        item.setProduct(product);
        return item;
    }

    /**
     * Calculates the total price of all items in a basket.
     *
     * @param items list of BasketItemEntity
     * @return sum of amount * price for every item
     */
    private double calculateTotalPrice(List<BasketItemEntity> items) {
        if (items == null || items.isEmpty()) {
            return 0.0;
        }
        return items.stream()
                .mapToDouble(i -> i.getAmount() * i.getPrice())
                .sum();
    }
}