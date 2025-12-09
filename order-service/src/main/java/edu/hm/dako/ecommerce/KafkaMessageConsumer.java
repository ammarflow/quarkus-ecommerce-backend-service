package edu.hm.dako.ecommerce;

import edu.hm.dako.ApiException;
import edu.hm.dako.checkout.CheckoutServiceApi;
import edu.hm.dako.checkout.model.Basket;
import io.smallrye.reactive.messaging.annotations.Blocking;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.reactive.messaging.Incoming;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Consumes messages from the Kafka messaging system to process new orders asynchronously.
 *
 * <p>This consumer listens to the "orders" topic. Upon receiving a message containing a basket ID,
 * it retrieves the full basket data from the Checkout Service and triggers the local creation
 * of the order entity.
 */
@ApplicationScoped
public class KafkaMessageConsumer {

    private static final Logger LOGGER = Logger.getLogger(KafkaMessageConsumer.class.getName());

    @Inject
    private OrderService orderService;

    @Inject
    private KeycloakOidcClient keycloakOidcClient;

    private final CheckoutServiceApi checkoutServiceApi;

    /**
     * Constructor for dependency injection.
     * Initializes the REST client for the checkout service.
     *
     * @param apiClientsFactory The factory used to create API clients for external service communication.
     */
    @Inject
    public KafkaMessageConsumer(final ApiClientsFactory apiClientsFactory) {
        this.checkoutServiceApi = new CheckoutServiceApi(apiClientsFactory.getApiClient(
                "http://localhost:8083"));
    }

    /**
     * Processes incoming Kafka messages containing a Basket ID.
     *
     * @param messageData The raw message payload, expected to be a UUID string representing the basket ID.
     */
    @Blocking
    @Incoming("orders")
    @Transactional
    public void process(final String messageData) {
        String rawId = messageData.replace("\"", "");
        UUID basketId;
        try {
            basketId = UUID.fromString(rawId);
        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.SEVERE, "Received invalid UUID format in Kafka message: {0}", rawId);
            return;
        }

        try {
            String serviceToken = keycloakOidcClient.createToken("admin", "admin");
            Map<String, String> headers = new HashMap<>();
            headers.put("Authorization", "Bearer " + serviceToken);

            Basket basket = checkoutServiceApi.getBasket(basketId, headers);
            // mockGetBasket();
            orderService.handleNewOrder(basket);

        } catch (IOException | ApiException e) {
            LOGGER.log(Level.SEVERE, "Failed to process order creation for basket ID: " + basketId, e);
        }
    }

//    private void mockGetBasket() {
//        Basket basket = new Basket();
//        basket.setBasketItems();
//        return basket;
//    }
}