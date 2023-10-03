package edu.hm.dako.ecommerce;

import edu.hm.dako.ApiClient;
import edu.hm.dako.ApiException;
import edu.hm.dako.authentication.AuthenticationServiceApi;
import edu.hm.dako.authentication.model.LoginPostData;
import edu.hm.dako.authentication.model.LoginResultData;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;

import java.util.logging.Logger;


@Path("/")
public class FrontendService {

    private static final Logger LOGGER = Logger.getLogger(FrontendService.class.getName());

    @GET
    @Path("orders")
    public String getOrders(@HeaderParam("Authorization") String authorizationHeaderValue) {
        // fetching orders is only possible for logged-in users
        return """
                [
                    {
                        "orderId": "1",
                        "userId": "12345",
                        "totalPrice": "223.00",
                        "items": [
                            {
                              "productId": "hdmdu0t80yjkfqselfc",
                              "name": "shoes",
                              "quantity": 2,
                              "price": 100.00,
                              "shortDesc": "Nulla facilisi. Curabitur at lacus ac velit ornare lobortis.",
                              "description": "Cras sagittis. Praesent nec nisl a purus blandit viverra. Ut leo. Donec quam felis, ultricies nec, pellentesque eu, pretium quis, sem. Fusce a quam."
                            },
                            {
                              "productId": "3dc7fiyzlfmkfqseqam",
                              "name": "bags",
                              "quantity": 1,
                              "price": 23.00,
                              "shortDesc": "Nulla facilisi. Curabitur at lacus ac velit ornare lobortis.",
                              "description": "Cras sagittis. Praesent nec nisl a purus blandit viverra. Ut leo. Donec quam felis, ultricies nec, pellentesque eu, pretium quis, sem. Fusce a quam."
                            }
                        ]
                    },{
                        "orderId": "2",
                        "userId": "12345",
                        "totalPrice": "123.00",
                        "items": [
                            {
                              "productId": "hdmdu0t80yjkfqselfc",
                              "name": "shoes",
                              "quantity": 1,
                              "price": 100.00,
                              "shortDesc": "Nulla facilisi. Curabitur at lacus ac velit ornare lobortis.",
                              "description": "Cras sagittis. Praesent nec nisl a purus blandit viverra. Ut leo. Donec quam felis, ultricies nec, pellentesque eu, pretium quis, sem. Fusce a quam."
                            },
                            {
                              "productId": "3dc7fiyzlfmkfqseqam",
                              "name": "bags",
                              "quantity": 1,
                              "price": 23.00,
                              "shortDesc": "Nulla facilisi. Curabitur at lacus ac velit ornare lobortis.",
                              "description": "Cras sagittis. Praesent nec nisl a purus blandit viverra. Ut leo. Donec quam felis, ultricies nec, pellentesque eu, pretium quis, sem. Fusce a quam."
                            }
                        ]
                    }
                    
                  ]""";
    }



    @DELETE
    @Path("orders")
    public String cancelOrder(String orderData, @HeaderParam("Authorization") String authorizationHeaderValue) {
        // cancelling orders is only possible for logged-in users
        LOGGER.info("received data to cancel an order, needs to be forwarded to order service: " + orderData);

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
        LOGGER.info("received data about a new product, needs to be forwarded to product service: " + data);

        return null;
    }

    @POST
    @Path("checkout")
    public String checkout(String data, @HeaderParam("Authorization") String authorizationHeaderValue) {
        // adding products is only possible for logged-in users
        LOGGER.info("received checkout data, needs to be forwarded to checkout service: " + data);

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
