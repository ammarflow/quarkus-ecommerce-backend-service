package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.hm.dako.ApiClient;
import edu.hm.dako.checkout.CheckoutServiceApi;
import edu.hm.dako.checkout.model.Basket;
import edu.hm.dako.checkout.model.BasketEvent;
import io.smallrye.reactive.messaging.annotations.Blocking;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.reactive.messaging.Incoming;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Consumes Kafka events from the Checkout Service and initiates order processing.
 */
@ApplicationScoped
public class KafkaMessageConsumer {

    private static final Logger LOGGER = Logger.getLogger(KafkaMessageConsumer.class.getName());

    @Inject
    OrderService orderService;

    @Inject
    KeycloakOidcClient keycloakOidcClient;

    @Inject
    ObjectMapper objectMapper;

    /**
     * Processes incoming basket events.
     * Extracts the basket ID and fetches full details via REST.
     *
     * @param messageData The JSON string containing the BasketEvent.
     */
    @Blocking
    @Incoming("orders")
    @Transactional
    public void process(final String messageData) {
        try {
            BasketEvent basketEvent = objectMapper.readValue(messageData, BasketEvent.class);

            if (basketEvent == null || basketEvent.getBasketId() == null) {
                LOGGER.warning("Received invalid or null BasketEvent.");
                return;
            }

            String serviceToken = fetchServiceToken();
            CheckoutServiceApi checkoutServiceApi = getCheckoutServiceApi(serviceToken);

            Basket basket = checkoutServiceApi.getBasket(basketEvent.getBasketId());

            if (basket != null) {
                orderService.handleNewOrder(basket);
            }

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error while processing Kafka message: " + e.getMessage(), e);
        }
    }

    private String fetchServiceToken() throws IOException {
        return "Bearer " + keycloakOidcClient.createToken("order-service", "order-service");
    }

    private CheckoutServiceApi getCheckoutServiceApi(final String token) {
        ApiClient apiClient = new ApiClient();
        apiClient.setBasePath("http://localhost:8083");
        apiClient.addDefaultHeader("Authorization", token);
        return new CheckoutServiceApi(apiClient);
    }
}