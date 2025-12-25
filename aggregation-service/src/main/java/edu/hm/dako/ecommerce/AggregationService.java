package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.hm.dako.ApiClient;
import edu.hm.dako.product.ProductServiceApi;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Response;
import edu.hm.dako.ApiException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * This service is the only service used by the frontend and needs to forward requests to the other service
 * of the online shop.
 */
@Path("/")
public class AggregationService {

    private static final Logger LOGGER = Logger.getLogger(AggregationService.class.getName());

    @Inject
    private SecurityIdentity identity;

    @Inject
    private ObjectMapper objectMapper;

    @Inject
    private AggregationProductMapper productMapper;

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
        LOGGER.info("Received getOrders Call with Authorization header " + authorizationHeaderValue);
        // fetching orders is only possible for logged-in users
        validateToken(authorizationHeaderValue);

        // TODO replace testOrders with real orders
        List<Order> orders = new ArrayList<>();

        orders.add(TestDataUtil.generateTestOrder());

        orders.add(TestDataUtil.generateTestOrder());

        return orders;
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
        // cancelling orders is only possible for logged-in users
        validateToken(authorizationHeaderValue);
        try {
            LOGGER.info("received data to cancel an order with Authorization header " + authorizationHeaderValue
                    + ", needs to be forwarded to order service: " + objectMapper.writeValueAsString(orderData));
        } catch (JsonProcessingException e) {
            LOGGER.log(Level.SEVERE, "Could not unmarshall order Data " + orderData);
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
        // adding products is only possible for logged-in users
        validateToken(authorizationHeaderValue);
        try {
            LOGGER.info("received checkout data with Authorization header " + authorizationHeaderValue
                    + ", needs to be forwarded to checkout service: " + objectMapper.writeValueAsString(cart));
        } catch (JsonProcessingException e) {
            LOGGER.log(Level.SEVERE, "Could not unmarshall cart Data " + cart);
        }
    }

    /**
     * Validates the token.
     *
     * @param authorizationHeaderValue - the JWT token that needs to be validated.
     */
    private void validateToken(final String authorizationHeaderValue) {
        if (authorizationHeaderValue == null) {
            // return HTTP Status Code 401 Unauthorized
            throw new WebApplicationException(Response.status(401).build());
        } else {
            LOGGER.info("Forwarding the authorizationHeader to Authentication Service for Validation");
            // TODO validate Token with Authentication Service
        }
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
        if (verifyThatUserIsInRole("webshopadmin")) {
            LOGGER.info("received getBalance request with Authorization header " + authorizationHeaderValue
                    + ", needs to be forwarded to payment service");
            return TestDataUtil.generateTestBalance();
        } else {
            throw new WebApplicationException(Response.Status.UNAUTHORIZED);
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

    private ApiClient getApiClient(final String basePath, final String authorizationHeaderValue) {
        ApiClient apiClient = new ApiClient();
        if (authorizationHeaderValue != null && !authorizationHeaderValue.isBlank()) {
            apiClient.addDefaultHeader("Authorization", authorizationHeaderValue);
        }
        apiClient.setBasePath(basePath);
        return apiClient;
    }
}
