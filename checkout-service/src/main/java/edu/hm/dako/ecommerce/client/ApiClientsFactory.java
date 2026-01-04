package edu.hm.dako.ecommerce.client;

import edu.hm.dako.ApiClient;
import edu.hm.dako.ecommerce.keycloak.KeycloakOidcClient;
import edu.hm.dako.ecommerce.security.SecurityValidator;
import edu.hm.dako.payment.PaymentServiceApi;
import edu.hm.dako.product.ProductServiceApi;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Builds typed API clients for downstream services using a service token.
 */
@ApplicationScoped
public class ApiClientsFactory {

    private static final Logger LOGGER = Logger.getLogger(ApiClientsFactory.class.getName());

    @ConfigProperty(name = "checkout.payment-service.base-url")
    private String paymentServiceBaseUrl;

    @ConfigProperty(name = "checkout.product-service.base-url")
    private String productServiceBaseUrl;

    @Inject
    private KeycloakOidcClient keycloakOidcClient;

    @Inject
    private SecurityValidator securityValidator;

    /**
     * Creates a client for the Payment Service.
     *
     * @return PaymentServiceApi client using a service token
     */
    public PaymentServiceApi getPaymentServiceApi() {
        ApiClient apiClient = getApiClient(paymentServiceBaseUrl);
        return new PaymentServiceApi(apiClient);
    }

    /**
     * Creates a client for the Product Service.
     *
     * @return ProductServiceApi client using a service token
     */
    public ProductServiceApi getProductServiceApi() {
        ApiClient apiClient = getApiClient(productServiceBaseUrl);
        return new ProductServiceApi(apiClient);
    }

    /**
     * Creates an ApiClient for a downstream service using a service token.
     *
     * @param basePath base URL of the target service
     * @return configured ApiClient instance
     */
    private ApiClient getApiClient(final String basePath) {
        ApiClient apiClient = new ApiClient();
        apiClient.setBasePath(basePath);

        String serviceToken = getServiceToken();
        apiClient.addDefaultHeader("Authorization", serviceToken);

        return apiClient;
    }

    /**
     * Creates a service access token using client credentials.
     *
     * @return Authorization header value ("Bearer ...")
     */
    private String getServiceToken() {
        try {
            return "Bearer " + keycloakOidcClient.getClientToken();
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed to obtain client token from Keycloak", e);
            throw securityValidator.problem(
                    Response.Status.INTERNAL_SERVER_ERROR,
                    "Service authentication failed",
                    "Could not obtain client token from Keycloak", e
            );
        }
    }
}
