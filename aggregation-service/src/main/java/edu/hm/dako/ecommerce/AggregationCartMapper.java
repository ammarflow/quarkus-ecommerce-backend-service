package edu.hm.dako.ecommerce;

import edu.hm.dako.checkout.model.Basket;
import edu.hm.dako.checkout.model.BasketItem;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Maps the frontend Cart model to the Checkout service Basket model.
 */
@ApplicationScoped
public class AggregationCartMapper {

    private static final Logger LOGGER = Logger.getLogger(AggregationCartMapper.class.getName());

    /**
     * Converts a Cart (frontend model) into a Basket (checkout-openapi model).
     *
     * <p>
     * Only product_id and amount are set; all other product fields are
     * read-only in the Checkout API and will be filled later by the Product Service.
     * </p>
     *
     * @param cart the incoming cart from the frontend
     * @return Basket model for the Checkout service
     * @throws WebApplicationException with 400 if the cart is invalid
     */
    public Basket toBasket(final Cart cart) {

        if (cart == null || cart.getCartItems() == null || cart.getCartItems().isEmpty()) {
            throw new WebApplicationException("Cart is empty", Response.Status.BAD_REQUEST);
        }

        Basket basket = new Basket();
        List<BasketItem> items = new ArrayList<>();

        for (CartItem cartItem : cart.getCartItems()) {
            if (cartItem == null) {
                throw new WebApplicationException("Cart contains null item", Response.Status.BAD_REQUEST);
            }
            if (cartItem.getProduct() == null) {
                throw new WebApplicationException("Cart item is missing product", Response.Status.BAD_REQUEST);
            }

            final String id = cartItem.getProduct().getId();
            LOGGER.info("cartItem: productId=" + id + ", amount=" + cartItem.getAmount());

            if (id == null || id.isBlank()) {
                throw new WebApplicationException("Missing product id in cart item", Response.Status.BAD_REQUEST);
            }
            if (cartItem.getAmount() <= 0) {
                throw new WebApplicationException("amount must be >= 1", Response.Status.BAD_REQUEST);
            }

            final UUID productId;
            try {
                productId = UUID.fromString(id.trim());
            } catch (IllegalArgumentException e) {
                LOGGER.warning("[AGG] Invalid product id received: '" + id + "'");
                throw new WebApplicationException("product id is not a valid UUID", Response.Status.BAD_REQUEST);
            }

            edu.hm.dako.checkout.model.Product product = new edu.hm.dako.checkout.model.Product();
            product.setProductId(productId);

            BasketItem basketItem = new BasketItem();
            basketItem.setAmount(cartItem.getAmount());
            basketItem.setProduct(product);

            items.add(basketItem);
        }

        basket.setBasketItems(items);
        return basket;
    }
}