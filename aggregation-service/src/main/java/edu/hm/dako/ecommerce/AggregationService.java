package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.hm.dako.ApiClient;
import edu.hm.dako.ApiException;
import edu.hm.dako.checkout.CheckoutServiceApi;
import edu.hm.dako.checkout.model.Basket;
import edu.hm.dako.order.OrderServiceApi;
import edu.hm.dako.payment.PaymentServiceApi;
import edu.hm.dako.product.ProductServiceApi;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Response;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * This service is the only service used by the frontend and needs to forward requests to the other service
 * of the online shop.
 */
@Path("/")
public class AggregationService {

    private static final Logger LOGGER = Logger.getLogger(AggregationService.class.getName());
    private static final String BEARER_PREFIX = "Bearer ";
    @Inject
    private SecurityIdentity identity;
    @Inject
    private ObjectMapper objectMapper;
    @Inject
    private AggregationProductMapper productMapper;
    @Inject
    private AggregationCartMapper cartMapper;
    @Inject
    private AggregationOrderMapper orderMapper;
    @Inject
    private AggregationPaymentMapper paymentMapper;

    /**
     * Returns the orders of the user identified by the JWT token.
     *
     * @param authorizationHeaderValue - the JWT token
     * @return - the orders of the users.
     */
    @GET
    @Path("orders")
    @Produces("application/json")
    public List<Order> getOrders(@HeaderParam("Authorization") final String authorizationHeaderValue) {
        LOGGER.info("Received getOrders Call");
        validateToken(authorizationHeaderValue);

        try {
            final OrderServiceApi api = getOrderServiceApi(authorizationHeaderValue);
            final List<edu.hm.dako.order.model.Order> clientOrders = api.getOrders().getOrders();

            final List<Order> result = new ArrayList<>();
            for (edu.hm.dako.order.model.Order clientOrder : clientOrders) {
                result.add(orderMapper.toLocalOrder(clientOrder));
            }
            return result;

        } catch (ApiException e) {
            LOGGER.log(Level.SEVERE, "Order Service API Error: " + e.getMessage(), e);
            throw new WebApplicationException("Order Service API Error", Response.Status.BAD_GATEWAY);
        } catch (ProcessingException e) {
            LOGGER.log(Level.SEVERE, "Order Service Unreachable", e);
            throw new WebApplicationException("Order Service Unavailable", Response.Status.SERVICE_UNAVAILABLE);
        }
    }

    /**
     * Cancels the order provided as a request parameter for the user identified by the JWT token.
     *
     * @param orderData                - the order that should be cancelled.
     * @param authorizationHeaderValue - the JWT token
     */
    @DELETE
    @Path("orders")
    public void cancelOrder(final Order orderData, @HeaderParam("Authorization") final String authorizationHeaderValue) {
        validateToken(authorizationHeaderValue);

        if (orderData == null || orderData.getOrderId() == null) {
            throw new WebApplicationException("Invalid Order Data", Response.Status.BAD_REQUEST);
        }

        try {
            LOGGER.info("Forwarding cancelOrder to Order Service: " + orderData.getOrderId());
            final OrderServiceApi api = getOrderServiceApi(authorizationHeaderValue);

            api.cancelOrder(UUID.fromString(orderData.getOrderId()));

        } catch (ApiException e) {
            LOGGER.log(Level.SEVERE, "Failed to cancel order: " + e.getCode(), e);
            throw new WebApplicationException("Could not cancel order: " + e.getMessage(),
                    Response.Status.fromStatusCode(e.getCode()));
        } catch (IllegalArgumentException e) {
            throw new WebApplicationException("Invalid UUID format", Response.Status.BAD_REQUEST);
        } catch (ProcessingException e) {
            LOGGER.log(Level.SEVERE, "Order Service Unreachable", e);
            throw new WebApplicationException("Order Service Unavailable", Response.Status.SERVICE_UNAVAILABLE);
        }
    }

    /**
     * Fetches all available products from the Product Service.
     *
     * @param authorizationHeaderValue The JWT token (optional for GET, but passed if present).
     * @return A list of products available in the shop.
     */
    @GET
    @Path("products")
    public List<Product> getProducts(@HeaderParam("Authorization") final String authorizationHeaderValue) {
        try {
            String token = authorizationHeaderValue != null ? authorizationHeaderValue : "";
            ProductServiceApi api = getProductServiceApi(token);

            List<edu.hm.dako.product.model.Product> clientProducts = api.getProducts().getItems();

            List<Product> localProducts = new ArrayList<>();
            if (clientProducts != null) {
                for (edu.hm.dako.product.model.Product clientProduct : clientProducts) {
                    localProducts.add(productMapper.toLocalProduct(clientProduct));
                }
            }
            return localProducts;

        } catch (ApiException e) {
            LOGGER.log(Level.SEVERE, "Product Service API Error", e);
            throw new WebApplicationException("Product Service API Error: " + e.getMessage(), e, Response.Status.BAD_GATEWAY);
        } catch (ProcessingException e) {
            LOGGER.log(Level.SEVERE, "Product Service Unreachable", e);
            throw new WebApplicationException("Product Service Unavailable", e, Response.Status.SERVICE_UNAVAILABLE);
        }
    }

    /**
     * Adds a new product to the online shop. Only accessible by admins.
     *
     * @param productData              The product data to be added.
     * @param authorizationHeaderValue The JWT token of the admin user.
     * @return The created product returned by the Product Service.
     */
    @POST
    @Path("products")
    public Product addProduct(final Product productData, @HeaderParam("Authorization") final String authorizationHeaderValue) {
        validateToken(authorizationHeaderValue);

        if (!verifyThatUserIsInRole("webshopadmin")) {
            LOGGER.warning("User tried to add product without admin rights.");
            throw new WebApplicationException("Admins only", Response.Status.FORBIDDEN);
        }

        try {
            LOGGER.info("Forwarding addProduct request to Product Service");
            ProductServiceApi api = getProductServiceApi(authorizationHeaderValue);

            edu.hm.dako.product.model.Product clientProductInput = productMapper.toClientProduct(productData);

            edu.hm.dako.product.model.Product clientProductResult = api.addProduct(clientProductInput);

            return productMapper.toLocalProduct(clientProductResult);

        } catch (ApiException e) {
            LOGGER.log(Level.SEVERE, "Product Service API Error during addProduct", e);
            throw new WebApplicationException("Product Service refused request: " + e.getMessage(), e, Response.Status.BAD_REQUEST);
        } catch (ProcessingException e) {
            LOGGER.log(Level.SEVERE, "Product Service Unreachable during addProduct", e);
            throw new WebApplicationException("Product Service Unavailable", e, Response.Status.SERVICE_UNAVAILABLE);
        }
    }

    /**
     * Checkout the shopping cart for the user identified by the JWT token.
     *
     * @param cart                     - the shopping cart with the list of products.
     * @param authorizationHeaderValue - the JWT token of the user.
     */
    @POST
    @Path("checkout")
    public void checkout(final Cart cart, @HeaderParam("Authorization") final String authorizationHeaderValue) {
        validateToken(authorizationHeaderValue);

        final Basket basket = cartMapper.toBasket(cart);

        try {
            CheckoutServiceApi checkoutServiceApi = getCheckoutServiceApi(authorizationHeaderValue);
            checkoutServiceApi.initializeBasket(basket);

            String userName = identity.getPrincipal() != null ? identity.getPrincipal().getName() : "<unknown>";

            LOGGER.info("received checkout data with Authorization header " + authorizationHeaderValue
                    + ", needs to be forwarded to checkout service: " + objectMapper.writeValueAsString(cart)
                    + " user=" + userName);

        } catch (ApiException e) {
            LOGGER.log(Level.SEVERE,
                    "Checkout service call failed, status=" + e.getCode()
                            + ", response=" + e.getResponseBody(), e);
            throw new WebApplicationException("Checkout service error", Response.Status.BAD_GATEWAY);
        } catch (JsonProcessingException e) {
            LOGGER.log(Level.WARNING, "Could not serialize cart for logging", e);
        }
    }

    /**
     * Validates the Authorization header and ensures that a logged-in user exists.
     *
     * @param authorizationHeaderValue the incoming Authorization header (expected: 'Bearer {@code <jwt>}')
     */
    private void validateToken(final String authorizationHeaderValue) {

        if (authorizationHeaderValue == null || authorizationHeaderValue.isBlank()) {
            LOGGER.warning("validateToken: Missing or blank Authorization header");
            throw new WebApplicationException(Response.Status.UNAUTHORIZED);
        }

        if (!authorizationHeaderValue.startsWith(BEARER_PREFIX)) {
            LOGGER.warning("validateToken: Authorization header must start with 'Bearer '");
            throw new WebApplicationException(Response.Status.UNAUTHORIZED);
        }

        if (!verifyThatUserIsLoggedIn()) {
            LOGGER.warning("validateToken: SecurityIdentity anonymous or missing principal");
            throw new WebApplicationException(Response.Status.UNAUTHORIZED);
        }

        LOGGER.fine("validateToken: token accepted for user "
                + (identity.getPrincipal() != null ? identity.getPrincipal().getName() : "<unknown>"));
    }

    /**
     * Receives the current balance of the webshop including the individual transactions.
     * This endpoint can only be called by admin users.
     *
     * @param authorizationHeaderValue - the JWT token of the calling user.
     * @return the current balance including the individual transactions.
     */
    @GET
    @Path("balance")
    public Balance getBalance(@HeaderParam("Authorization") final String authorizationHeaderValue) {
        // getting the balance is only possible for logged-in admin users
        validateToken(authorizationHeaderValue);

        if (verifyThatUserIsInRole("webshopadmin") || verifyThatUserIsInRole("user")) {
            LOGGER.info("Forwarding getBalance request to Payment Service");

            try {
                PaymentServiceApi api = getPaymentServiceApi(authorizationHeaderValue);
                edu.hm.dako.payment.model.Balance clientBalance = api.getBalance();
                return paymentMapper.toLocalBalance(clientBalance);

            } catch (ApiException e) {
                LOGGER.log(Level.SEVERE, "Payment Service API Error: " + e.getCode(), e);
                throw new WebApplicationException("Payment Service Error", Response.Status.BAD_GATEWAY);
            } catch (ProcessingException e) {
                LOGGER.log(Level.SEVERE, "Payment Service Unreachable", e);
                throw new WebApplicationException("Payment Service Unavailable", Response.Status.SERVICE_UNAVAILABLE);
            }
        } else {
            throw new WebApplicationException("Role 'user' or 'webshopadmin' required", Response.Status.FORBIDDEN);
        }
    }

    private boolean verifyThatUserIsLoggedIn() throws WebApplicationException {
        return identity != null && !identity.isAnonymous() && identity.getPrincipal().getName() != null;
    }

    private boolean verifyThatUserIsInRole(final String roleName) {
        return verifyThatUserIsLoggedIn() && identity.hasRole(roleName);
    }

    private ProductServiceApi getProductServiceApi(final String authorizationHeaderValue) {
        String productServiceUrl = "http://localhost:8082";
        ApiClient apiClient = getApiClient(productServiceUrl, authorizationHeaderValue);
        return new ProductServiceApi(apiClient);
    }

    private CheckoutServiceApi getCheckoutServiceApi(final String authorizationHeaderValue) {
        String checkoutServiceBasePath = "http://localhost:8083";
        ApiClient apiClient = getApiClient(checkoutServiceBasePath, authorizationHeaderValue);
        return new CheckoutServiceApi(apiClient);
    }

    private OrderServiceApi getOrderServiceApi(final String authorizationHeaderValue) {
        return new OrderServiceApi(getApiClient("http://localhost:8084", authorizationHeaderValue));
    }

    private PaymentServiceApi getPaymentServiceApi(final String authorizationHeaderValue) {
        return new PaymentServiceApi(getApiClient("http://localhost:8081", authorizationHeaderValue));
    }

    private ApiClient getApiClient(final String basePath, final String authorizationHeaderValue) {
        ApiClient apiClient = new ApiClient();
        if (authorizationHeaderValue != null && !authorizationHeaderValue.isBlank()) {
            apiClient.addDefaultHeader("Authorization", authorizationHeaderValue);
        }
        apiClient.setBasePath(basePath);
        return apiClient;
    }
}
