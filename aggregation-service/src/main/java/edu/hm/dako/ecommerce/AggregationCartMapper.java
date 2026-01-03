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
        requireCart(cart);

        final Basket basket = new Basket();
        final List<BasketItem> items = new ArrayList<>();

        for (CartItem cartItem : cart.getCartItems()) {
            items.add(toBasketItem(cartItem));
        }

        basket.setBasketItems(items);
        return basket;
    }

    /**
     * Ensures the cart exists and contains at least one item.
     *
     * @param cart frontend cart
     * @throws WebApplicationException if the cart is null/empty (HTTP 400)
     */
    private void requireCart(final Cart cart) {
        if (cart == null || cart.getCartItems() == null || cart.getCartItems().isEmpty()) {
            throw badRequest("Cart is empty");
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
        requireCartItem(cartItem);
        requireCartItemProduct(cartItem);

        final UUID productId = parseProductId(cartItem.getProduct().getId());
        requirePositiveAmount(cartItem.getAmount());

        final Product product = new Product();
        product.setProductId(productId);

        final BasketItem basketItem = new BasketItem();
        basketItem.setAmount(cartItem.getAmount());
        basketItem.setProduct(product);

        return basketItem;
    }

    /**
     * Ensures the cart item is not null.
     *
     * @param cartItem frontend cart item
     * @throws WebApplicationException if the item is null (HTTP 400)
     */
    private void requireCartItem(final CartItem cartItem) {
        if (cartItem == null) {
            throw badRequest("Cart contains null item");
        }
    }

    /**
     * Ensures the cart item contains a product.
     *
     * @param cartItem frontend cart item
     * @throws WebApplicationException if the product is missing (HTTP 400)
     */
    private void requireCartItemProduct(final CartItem cartItem) {
        if (cartItem.getProduct() == null) {
            throw badRequest("Cart item is missing product");
        }
    }

    /**
     * Ensures the quantity is positive.
     *
     * @param amount requested quantity
     * @throws WebApplicationException if amount is <= 0 (HTTP 400)
     */
    private void requirePositiveAmount(final int amount) {
        if (amount <= 0) {
            throw badRequest("amount must be >= 1");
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
            throw badRequest("Missing product id in cart item");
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
     * Builds an HTTP 400 WebApplicationException with the given message.
     *
     * @param message error message
     * @return WebApplicationException (HTTP 400)
     */
    private WebApplicationException badRequest(final String message) {
        return new WebApplicationException(message, Response.Status.BAD_REQUEST);
    }
}