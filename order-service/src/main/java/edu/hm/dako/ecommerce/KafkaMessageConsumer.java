package edu.hm.dako.ecommerce;

import edu.hm.dako.checkout.CheckoutServiceApi;
import edu.hm.dako.checkout.model.Basket;
import io.smallrye.reactive.messaging.annotations.Blocking;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.reactive.messaging.Incoming;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

@Transactional
@ApplicationScoped
public class KafkaMessageConsumer {

    private static final Logger LOGGER = Logger.getLogger(KafkaMessageConsumer.class.getName());

    @Inject
    private OrderService orderService;

    @Inject
    private KeycloakOidcClient keycloakOidcClient;

    private final CheckoutServiceApi checkoutServiceApi;

    @Inject
    public KafkaMessageConsumer(ApiClientsFactory apiClientsFactory) {
        this.checkoutServiceApi = new CheckoutServiceApi(apiClientsFactory.getApiClient("http://localhost:8083"));
    }

    @Blocking
    @Incoming("orders")
    public void process(final String messageData) {
        String rawId = messageData.replace("\"", "");
        UUID basketId;
        try {
            basketId = UUID.fromString(rawId);
        } catch (IllegalArgumentException e) {
            LOGGER.severe("Error: Received ID is not a valid UUID: " + rawId);
            return;
        }

        try {
            String serviceToken = keycloakOidcClient.createToken("admin", "admin");

            Map<String, String> headers = new HashMap<>();
            headers.put("Authorization", "Bearer " + serviceToken);
            Basket basket = checkoutServiceApi.getBasket(basketId, headers);
            orderService.handleNewOrder(basket);

        } catch (Exception e) {
            LOGGER.severe("Error processing Basket " + basketId + ": " + e.getMessage());
        }
    }
}