package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Response;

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
     * Returns the products offered by the online shop.
     *
     * @return - a list of products.
     */
    @GET
    @Path("products")
    public List<Product> getProducts() {
        // viewing products is possible for the public
        List<Product> products = new ArrayList<>();

        products.add(TestDataUtil.generateTestProduct());
        products.add(TestDataUtil.generateTestProduct());
        products.add(TestDataUtil.generateTestProduct());
        Product productWithoutStock = TestDataUtil.generateTestProduct();
        productWithoutStock.setStock(0);
        products.add(productWithoutStock);
        products.add(TestDataUtil.generateTestProduct());
        products.add(TestDataUtil.generateTestProduct());

        return products;
    }

    /**
     * Adds a new product to the online shop.
     *
     * @param productData              - the product that should be added.
     * @param authorizationHeaderValue - the JWT token of the user.
     * @return - the product that has been added.
     */
    @POST
    @Path("products")
    public Product addProduct(final Product productData, @HeaderParam("Authorization") final String authorizationHeaderValue) {
        // adding products is only possible for logged-in admin users
        // TODO validate admin rights
        validateToken(authorizationHeaderValue);
        try {
            LOGGER.info("received data about a new product with Authorization header " + authorizationHeaderValue
                    + ", needs to be forwarded to product service: " + objectMapper.writeValueAsString(productData));
        } catch (JsonProcessingException e) {
            LOGGER.log(Level.SEVERE, "Could not unmarshall product Data " + productData);
        }
        // TODO return product with generated ID
        return null;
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
     * Method for the frontend to register new users.
     *
     * @param userCredentials - the user credentials.
     */
    @POST
    @Path("register")
    @Consumes("application/json")
    public void registerUser(final UserCredentials userCredentials) {
        try {
            LOGGER.info("received registration data needs to be forwarded to authentication service: "
                    + objectMapper.writeValueAsString(userCredentials));
        } catch (JsonProcessingException e) {
            LOGGER.log(Level.SEVERE, "Could not unmarshall registration Data " + userCredentials);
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
            LOGGER.info("received checkout data with Authorization header " + authorizationHeaderValue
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
}
