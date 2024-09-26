package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.hm.dako.ApiClient;
import edu.hm.dako.ApiException;
import edu.hm.dako.authentication.AuthenticationServiceApi;
import edu.hm.dako.authentication.model.LoginPostData;
import edu.hm.dako.authentication.model.LoginResultData;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.WebApplicationException;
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
     * Login method for the frontend.
     *
     * @param userCredentials - the user credentials.
     * @return - a UserData object including a JWT token and other data about the user
     * @throws ApiException - in case the authentication service could not be reached.
     */
    @POST
    @Path("login")
    @Consumes("application/json")
    @Produces("application/json")
    public UserData loginUser(final UserCredentials userCredentials) throws ApiException {
        ApiClient apiClient = new ApiClient();
        apiClient.setBasePath("http://localhost:8081");

        // apiClient.addDefaultHeader("Authorization", "Bearer ...."); for other services you can forward the
        // Authorization header using apiClient.addDefaultHeader without the need to define it in the yaml for each
        // operation

        AuthenticationServiceApi authenticationServiceApi = new AuthenticationServiceApi(apiClient);

        // Translate Frontend Data Model to Backend Data Model
        LoginPostData loginPostData = mapUserCredentialsToLoginPostData(userCredentials);
        LoginResultData loginResultData = authenticationServiceApi.login(loginPostData);

        // Translate backend Data Model to Frontend Data Model
        return mapLoginResultDataToUserData(loginResultData);
    }

    /**
     * This method translates the data UserCredentials model used by the Aggregation Service to the
     * LoginPostData data model used by the Authentication Service.
     *
     * @param userCredentials - user credentials received by the frontend.
     * @return the LoginPostData model containing the user credentials.
     */
    private LoginPostData mapUserCredentialsToLoginPostData(final UserCredentials userCredentials) {
        LoginPostData loginPostData = new LoginPostData();
        loginPostData.setEmail(userCredentials.getEmail());
        loginPostData.setPassword(userCredentials.getPassword());
        return loginPostData;
    }

    /**
     * This method translates the data LoginResultData model used by the Authentication Service to the
     * UserData data model used by the Aggregation Service.
     *
     * @param loginResultData - login result data received from the authentication service.
     * @return the UserData model containing the login result data.
     */
    private UserData mapLoginResultDataToUserData(final LoginResultData loginResultData) {
        UserData userData = new UserData();
        userData.setId(loginResultData.getUser().getId());
        userData.setEmail(loginResultData.getUser().getEmail());
        userData.setAccessLevel(loginResultData.getUser().getAccessLevel());
        userData.setAccessToken(loginResultData.getAccessToken());
        return userData;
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
}
