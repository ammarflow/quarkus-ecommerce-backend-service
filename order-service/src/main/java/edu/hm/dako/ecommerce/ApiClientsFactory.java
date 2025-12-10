package edu.hm.dako.ecommerce;

import edu.hm.dako.ApiClient;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Factory class to initialize API clients with the correct base path.
 * Basierend auf Screenshot image_ab6c5d.png
 */
@ApplicationScoped
public class ApiClientsFactory {
    /**
     * Initializes the ApiClient with the provided base path.
     * @param basePath The base URL of the target service (e.g., http://localhost:8083).
     * @return The configured ApiClient instance.
     */
    public ApiClient getApiClient(final String basePath) {
        ApiClient apiClient = new ApiClient();
        apiClient.setBasePath(basePath);
        return apiClient;
    }
}