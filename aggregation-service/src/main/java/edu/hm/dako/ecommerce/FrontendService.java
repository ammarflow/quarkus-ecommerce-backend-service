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
import org.apache.commons.lang3.RandomStringUtils;

import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.logging.Level;
import java.util.logging.Logger;


@Path("/")
public class FrontendService {

    private static final Logger LOGGER = Logger.getLogger(FrontendService.class.getName());

    @Inject
    private ObjectMapper objectMapper;

    @GET
    @Path("orders")
    @Produces({"application/json"})
    public List<Order> getOrders(@HeaderParam("Authorization") String authorizationHeaderValue) {
        LOGGER.info("Received getOrders Call with Authorization header " + authorizationHeaderValue);
        // TODO fetching orders is only possible for logged-in users
        // TODO replace testOrders with real orders
        List<Order> orders = new ArrayList<>();

        orders.add(generateTestOrder());

        orders.add(generateTestOrder());

        return orders;
    }

    private Order generateTestOrder() {
        Order order = new Order();
        // to generate random values
        Random javaRandom = new Random();
        order.setOrderId(javaRandom.nextInt());
        order.setUserId(javaRandom.nextInt());

        List<OrderItem> orderItems = new ArrayList<>();

        OrderItem orderItem1 = new OrderItem();
        orderItem1.setProductId(RandomStringUtils.randomAlphanumeric(10));
        orderItem1.setName("shoes");
        orderItem1.setQuantity(javaRandom.nextInt(50));
        orderItem1.setPrice(100.00);
        orderItem1.setShortDesc("ABC");
        orderItem1.setDescription("ABC DEF GHI ...");

        orderItems.add(orderItem1);

        OrderItem orderItem2 = new OrderItem();
        orderItem2.setProductId(RandomStringUtils.randomAlphanumeric(10));
        orderItem2.setName("bags");
        orderItem2.setQuantity(javaRandom.nextInt(50));
        orderItem2.setPrice(23.00);
        orderItem2.setShortDesc("Nulla facilisi.");
        orderItem2.setDescription("Cras sagittis. Praesent nec nisl a purus blandit viverra. ");

        orderItems.add(orderItem2);

        order.setItems(orderItems);

        order.setTotalPrice(calculateTotal(order.getItems()));
        return order;
    }
    private double calculateTotal(List<OrderItem> items) {
        double total = 0.0;

        for (OrderItem item : items) {
            total = total + item.getPrice() * item.getQuantity();
        }

        return total;
    }


    @DELETE
    @Path("orders")
    public String cancelOrder(Order orderData, @HeaderParam("Authorization") String authorizationHeaderValue) {
        // cancelling orders is only possible for logged-in users
        try {
            LOGGER.info("received data to cancel an order with Authorization header " + authorizationHeaderValue + ", needs to be forwarded to order service: " + objectMapper.writeValueAsString(orderData));
        } catch (JsonProcessingException e) {
            LOGGER.log(Level.SEVERE, "Could not unmarshall order Data " + orderData);
        }


        return null;
    }

    @GET
    @Path("products")
    public String getProducts() {
        // viewing products is possible for the public
        return """
                [
                    {
                      "id": "hdmdu0t80yjkfqselfc",
                      "name": "shoes",
                      "stock": 9,
                      "price": 399.99,
                      "shortDesc": "Nulla facilisi. Curabitur at lacus ac velit ornare lobortis.",
                      "description": "Cras sagittis. Praesent nec nisl a purus blandit viverra. Ut leo. Donec quam felis, ultricies nec, pellentesque eu, pretium quis, sem. Fusce a quam."
                    },
                    {
                      "id": "3dc7fiyzlfmkfqseqam",
                      "name": "bags",
                      "stock": 19,
                      "price": 299.99,
                      "shortDesc": "Nulla facilisi. Curabitur at lacus ac velit ornare lobortis.",
                      "description": "Cras sagittis. Praesent nec nisl a purus blandit viverra. Ut leo. Donec quam felis, ultricies nec, pellentesque eu, pretium quis, sem. Fusce a quam."
                    },
                    {
                      "id": "aoe8wvdxvrkfqsew67",
                      "name": "shirts",
                      "stock": 14,
                      "price": 149.99,
                      "shortDesc": "Nulla facilisi. Curabitur at lacus ac velit ornare lobortis.",
                      "description": "Cras sagittis. Praesent nec nisl a purus blandit viverra. Ut leo. Donec quam felis, ultricies nec, pellentesque eu, pretium quis, sem. Fusce a quam."
                    },
                    {
                      "id": "bmfrurdkswtkfqsf15j",
                      "name": "shorts",
                      "stock": 4,
                      "price": 109.99,
                      "shortDesc": "Nulla facilisi. Curabitur at lacus ac velit ornare lobortis.",
                      "description": "Cras sagittis. Praesent nec nisl a purus blandit viverra. Ut leo. Donec quam felis, ultricies nec, pellentesque eu, pretium quis, sem. Fusce a quam."
                    },
                    {
                      "id": "xwtmo5376nllwpvgo1",
                      "name": "TuscanyProduct",
                      "price": "100",
                      "stock": 5,
                      "shortDesc": "Very nice House in Tuscany",
                      "description": "House in an old Church"
                    }
                  ]""";
    }

    @POST
    @Path("products")
    public String addProduct(String data, @HeaderParam("Authorization") String authorizationHeaderValue) {
        // adding products is only possible for logged-in admin users
        LOGGER.info("received data about a new product with Authorization header " + authorizationHeaderValue + ", needs to be forwarded to product service: " + data);

        return null;
    }

    @POST
    @Path("checkout")
    public String checkout(String data, @HeaderParam("Authorization") String authorizationHeaderValue) {
        // adding products is only possible for logged-in users
        LOGGER.info("received checkout data with Authorization header " + authorizationHeaderValue + ", needs to be forwarded to checkout service: " + data);

        return null;
    }

    @POST
    @Path("login")
    @Consumes({"application/json"})
    @Produces({"application/json"})
    public LoginResultData loginUser(LoginPostData loginPostData) throws ApiException {
        ApiClient apiClient = new ApiClient();
        apiClient.setBasePath("http://localhost:8081");

        AuthenticationServiceApi authenticationServiceApi = new AuthenticationServiceApi(apiClient);
        return authenticationServiceApi.login(loginPostData);
    }
}
