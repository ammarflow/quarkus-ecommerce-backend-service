package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.hm.dako.ApiException;
import edu.hm.dako.api.CheckoutServiceApi;
import edu.hm.dako.model.Basket;
import io.smallrye.reactive.messaging.annotations.Blocking;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.reactive.messaging.Incoming;

import java.util.logging.Logger;

/**
 * This class consumes messages from a Kafka message broker.
 */
@Transactional
@ApplicationScoped
public class KafkaMessageConsumer {

    private static final Logger LOGGER = Logger.getLogger(KafkaMessageConsumer.class.getName());

    @Inject
    private ObjectMapper objectMapper;

    @Inject
    private DBService dbService;

    @Inject
    private OrderService orderService;

    @Inject
    private KeycloakOidcClient keycloakOidcClient; // Für den Admin-Token

//    @Inject
//    private CheckoutServiceApi checkoutClient;
    /**
     * This method is called whenever a new message is available in the Kafka message broker.
     *
     * @param messageData - the message data that was received from the Kafka message broker.
     * @throws JsonProcessingException - in case the data could not be parsed.
     */
    @Blocking
    @Incoming("orders")
    public void process(final String messageData) throws JsonProcessingException, ApiException {
        LOGGER.info("Successfully received data from Checkout " + messageData);

        String baskedIdString = messageData.replace("\"", "");

        try {
            String serviceToken = keycloakOidcClient.createToken("admin", "admin");

            Basket basketData = checkoutClient.getBasket(
                    basketIdString,
                    "Bearer " + serviceToken
            );

            LOGGER.info("Basket data successfully retrieved via REST.");

            orderService.handleNewOrder(basketData, serviceToken);

        } catch (Exception e) {
            LOGGER.severe("Error processing Basket " + basketIdString + ": " + e.getMessage());
        };
        dbService.createEntity(messageData);
    }
}
