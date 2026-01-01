package edu.hm.dako.ecommerce;

import edu.hm.dako.checkout.model.Basket;
import edu.hm.dako.checkout.model.BasketItem;
import edu.hm.dako.checkout.model.Product;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Maps a frontend {@link Cart} to the Checkout service {@link Basket}.
 */
@ApplicationScoped
public class AggregationCartMapper {

    private static final Logger LOGGER = Logger.getLogger(AggregationCartMapper.class.getName());

    /**
     * Converts the given frontend cart into a Checkout basket.
     *
     * <p>Only {@code product_id} and {@code amount} are set. Other product fields are filled by
     * downstream services.</p>
     *
     * @param cart frontend cart from the UI
     * @return basket to be sent to the Checkout service
     * @throws WebApplicationException if the cart is invalid (HTTP 400)
     */
    public Basket toBasket(final Cart cart) {
        validateCart(cart);

        final Basket basket = new Basket();
        final List<BasketItem> items = new ArrayList<>();

        for (CartItem cartItem : cart.getCartItems()) {
            items.add(toBasketItem(cartItem));
        }

        basket.setBasketItems(items);
        return basket;
    }

    /**
     * Validates that the cart exists and contains at least one item.
     *
     * @param cart frontend cart
     * @throws WebApplicationException if the cart is null/empty (HTTP 400)
     */
    private void validateCart(final Cart cart) {
        if (cart == null || cart.getCartItems() == null || cart.getCartItems().isEmpty()) {
            throwBadRequest("Cart is empty");
        }
    }

    /**
     * Maps a single cart item into a Checkout basket item.
     *
     * @param cartItem one cart item from the frontend
     * @return mapped basket item
     * @throws WebApplicationException if the item is invalid (HTTP 400)
     */
    private BasketItem toBasketItem(final CartItem cartItem) {
        if (cartItem == null) {
            throwBadRequest("Cart contains null item");
            return null;
        }
        if (cartItem.getProduct() == null) {
            throwBadRequest("Cart item is missing product");
            return null;
        }

        final UUID productId = parseProductId(cartItem.getProduct().getId());
        validateAmount(cartItem.getAmount());

        final Product product = new Product();
        product.setProductId(productId);

        final BasketItem basketItem = new BasketItem();
        basketItem.setAmount(cartItem.getAmount());
        basketItem.setProduct(product);

        return basketItem;
    }

    /**
     * Validates that the quantity is positive.
     *
     * @param amount requested quantity
     * @throws WebApplicationException if amount is <= 0 (HTTP 400)
     */
    private void validateAmount(final int amount) {
        if (amount <= 0) {
            throwBadRequest("amount must be >= 1");
        }
    }

    /**
     * Parses and validates a product id from the frontend.
     *
     * @param id product id as string
     * @return parsed UUID
     * @throws WebApplicationException if the id is missing or not a UUID (HTTP 400)
     */
    private UUID parseProductId(final String id) {
        if (id == null || id.isBlank()) {
            throwBadRequest("Missing product id in cart item");
        }

        final String trimmed = id.trim();
        LOGGER.info("[AGG] cartItem productId=" + trimmed);

        try {
            return UUID.fromString(trimmed);
        } catch (IllegalArgumentException e) {
            LOGGER.warning("[AGG] Invalid product id received: '" + trimmed + "'");
            throw new WebApplicationException("product id is not a valid UUID", e, Response.Status.BAD_REQUEST);
        }
    }

    /**
     * Throws an HTTP 400 WebApplicationException with the given message.
     *
     * @param message error message
     * @throws WebApplicationException always thrown (HTTP 400)
     */
    private void throwBadRequest(final String message) {
        throw new WebApplicationException(message, Response.Status.BAD_REQUEST);
    }
}