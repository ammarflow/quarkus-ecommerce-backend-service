package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.hm.dako.ApiClient;
import edu.hm.dako.ApiException;
import edu.hm.dako.checkout.CheckoutServiceApi;
import edu.hm.dako.checkout.model.Basket;
import edu.hm.dako.checkout.model.BasketEvent;
import io.smallrye.reactive.messaging.annotations.Blocking;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.reactive.messaging.Incoming;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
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

    private CheckoutServiceApi checkoutServiceApi;

    @Inject
    public KafkaMessageConsumer(final ApiClientsFactory apiClientsFactory) {
        this.checkoutServiceApi = new CheckoutServiceApi(apiClientsFactory.getApiClient("http://localhost:8083"));
    }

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
        LOGGER.info("Kafka Message received: " + messageData);
        try {
            BasketEvent basketEvent = objectMapper.readValue(messageData, BasketEvent.class);

            if (basketEvent == null || basketEvent.getBasketId() == null) {
                LOGGER.warning("Received invalid or null BasketEvent.");
                return;
            }

            UUID basketId = basketEvent.getBasketId();
            LOGGER.info("Processing Basket ID: " + basketId);

            String serviceToken = fetchServiceToken();
            Map<String, String> headers = Map.of("Authorization", "Bearer " + serviceToken);

            Basket basket = checkoutServiceApi.getBasket(basketId, headers);
            if (basket != null) {
                orderService.handleNewOrder(basket);
            }

        } catch (JsonProcessingException e) {
            LOGGER.log(Level.SEVERE, "Failed to parse Kafka JSON", e);
        } catch (IOException | ApiException e) {
            throw new RuntimeException(e);
        }
    }

    private String fetchServiceToken() throws IOException {
        return "Bearer " + keycloakOidcClient.createToken("order-service", "order-service");
    }
}