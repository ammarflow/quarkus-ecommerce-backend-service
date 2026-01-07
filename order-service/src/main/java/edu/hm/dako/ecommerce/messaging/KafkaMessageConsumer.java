package edu.hm.dako.ecommerce.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.hm.dako.ApiClient;
import edu.hm.dako.ApiException;
import edu.hm.dako.checkout.CheckoutServiceApi;
import edu.hm.dako.checkout.model.Basket;
import edu.hm.dako.checkout.model.BasketEvent;
import edu.hm.dako.ecommerce.keycloak.KeycloakOidcClient;
import edu.hm.dako.ecommerce.OrderService;
import io.smallrye.reactive.messaging.annotations.Blocking;
import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.eclipse.microprofile.reactive.messaging.Message;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletionStage;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Consumes Kafka events from the Checkout Service and initiates order processing.
 */
@ApplicationScoped
public class KafkaMessageConsumer {

    private static final Logger LOGGER = Logger.getLogger(KafkaMessageConsumer.class.getName());

    @Inject
    private OrderService orderService;

    @Inject
    private KeycloakOidcClient keycloakOidcClient;

    @Inject
    private ObjectMapper objectMapper;

    private CheckoutServiceApi checkoutServiceApi;

    /**
     * Initializes the API client for the Checkout Service.
     */
    @PostConstruct
    public void init() {
        ApiClient client = new ApiClient();
        client.setBasePath("http://localhost:8083");
        this.checkoutServiceApi = new CheckoutServiceApi(client);
    }

    /**
     * Processes incoming basket events.
     * Uses manual acknowledgement for reliability.
     *
     * @param message The Kafka message wrapper containing the JSON string.
     * @return CompletionStage for manual ack.
     */
    @Blocking
    @Incoming("orders")
    @Transactional
    public CompletionStage<Void> process(final Message<String> message) {
        String messageData = message.getPayload();
        LOGGER.info("Kafka Message received: " + messageData);
        try {
            BasketEvent basketEvent = objectMapper.readValue(messageData, BasketEvent.class);

            if (basketEvent == null || basketEvent.getBasketId() == null) {
                LOGGER.warning("Received invalid or null BasketEvent.");
                return message.ack();
            }

            UUID basketId = basketEvent.getBasketId();
            LOGGER.info("Processing Basket ID: " + basketId);

            String serviceToken = fetchServiceToken();
            LOGGER.info("SERVICE TOKEN (debug): " + serviceToken);
            Map<String, String> headers = Map.of("Authorization", "Bearer " + serviceToken);

            Basket basket = checkoutServiceApi.getBasket(basketId, headers);
            if (basket != null) {
                orderService.handleNewOrder(basket);
            }

        } catch (JsonProcessingException e) {
            LOGGER.log(Level.SEVERE, "Failed to parse Kafka JSON", e);
            return message.ack();
        } catch (WebApplicationException e) {
            LOGGER.log(Level.SEVERE, "Order processing failed permanently (e.g. Payment Error). Discarding message. Error: " + e.getMessage());
            return message.ack();
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Technical error during message processing: " + e.getMessage(), e);
            throw new IllegalStateException(e);
        } catch (ApiException e) {
            LOGGER.log(Level.SEVERE, "Couldn´t reach service: " + e.getMessage(), e);
            throw new IllegalStateException(e);
        }

        return message.ack();
    }

    /**
     * Fetches the raw access token for the order-service service account.
     *
     * @return The raw JWT token string (without "Bearer " prefix).
     * @throws IOException If the Keycloak client fails.
     */
    private String fetchServiceToken() throws IOException {
        return keycloakOidcClient.createClientToken();
    }
}