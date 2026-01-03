package edu.hm.dako.ecommerce;

import edu.hm.dako.ApiClient;
import edu.hm.dako.checkout.CheckoutServiceApi;
import edu.hm.dako.order.OrderServiceApi;
import edu.hm.dako.payment.PaymentServiceApi;
import edu.hm.dako.product.ProductServiceApi;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Factory for creating typed API clients for downstream services.
 */
@ApplicationScoped
public class ApiClientsFactory {

    /**
     * Creates a PaymentServiceApi client.
     *
     * @param authorizationHeaderValue Authorization header value (perhaps blank)
     * @return configured PaymentServiceApi client
     */
    public PaymentServiceApi getPaymentServiceApi(final String authorizationHeaderValue) {
        return new PaymentServiceApi(getApiClient("http://localhost:8081", authorizationHeaderValue));
    }

    /**
     * Creates a ProductServiceApi client.
     *
     * @param authorizationHeaderValue Authorization header value (perhaps blank)
     * @return configured ProductServiceApi client
     */
    public ProductServiceApi getProductServiceApi(final String authorizationHeaderValue) {
        String productServiceUrl = "http://localhost:8082";
        ApiClient apiClient = getApiClient(productServiceUrl, authorizationHeaderValue);
        return new ProductServiceApi(apiClient);
    }

    /**
     * Creates a CheckoutServiceApi client.
     *
     * @param authorizationHeaderValue Authorization header value (perhaps blank)
     * @return configured CheckoutServiceApi client
     */
    public CheckoutServiceApi getCheckoutServiceApi(final String authorizationHeaderValue) {
        String checkoutServiceBasePath = "http://localhost:8083";
        ApiClient apiClient = getApiClient(checkoutServiceBasePath, authorizationHeaderValue);
        return new CheckoutServiceApi(apiClient);
    }

    /**
     * Creates an OrderServiceApi client.
     *
     * @param authorizationHeaderValue Authorization header value (perhaps blank)
     * @return configured OrderServiceApi client
     */
    public OrderServiceApi getOrderServiceApi(final String authorizationHeaderValue) {
        return new OrderServiceApi(getApiClient("http://localhost:8084", authorizationHeaderValue));
    }

    /**
     * Creates a base ApiClient and attaches an Authorization header if present.
     *
     * @param basePath                 base URL of the downstream service
     * @param authorizationHeaderValue Authorization header value (perhaps blank)
     * @return configured ApiClient instance
     */
    public ApiClient getApiClient(final String basePath, final String authorizationHeaderValue) {
        ApiClient apiClient = new ApiClient();
        if (authorizationHeaderValue != null && !authorizationHeaderValue.isBlank()) {
            apiClient.addDefaultHeader("Authorization", authorizationHeaderValue);
        }
        apiClient.setBasePath(basePath);
        return apiClient;
    }
}