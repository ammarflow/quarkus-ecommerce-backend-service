package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.hm.dako.checkout.CheckoutServiceApi;
import edu.hm.dako.checkout.model.Basket;
import io.smallrye.reactive.messaging.annotations.Blocking;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.reactive.messaging.Incoming;

import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Consumes messages from the Kafka messaging system to process new orders asynchronously.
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
            LOGGER.info("MOCK Basket Daten für Basket-ID: " + basketId);

            Basket basket = mockGetBasket(basketId);

            /*
            String serviceToken = keycloakOidcClient.createToken("order-service", "orderservice");
            java.util.Map<String, String> headers = new java.util.HashMap<>();
            headers.put("Authorization", "Bearer " + serviceToken);
            Basket basket = checkoutServiceApi.getBasket(basketId, headers);
            */

            if (basket != null) {
                orderService.handleNewOrder(basket);
            }

        } catch (RuntimeException e) {
            // Wir fangen RuntimeException statt 'Exception', um Checkstyle 'IllegalCatch' zu genügen.
            LOGGER.log(Level.SEVERE, "Failed to process order creation for basket ID: " + basketId, e);
        }
    }

    /**
     * Erstellt ein vollständiges Mock-Basket-Objekt per JSON.
     * Dies umgeht das Problem fehlender Setter bei readOnly-Feldern in der generierten Klasse.
     * <p>
     * Die Backslashes am Ende der Zeilen im Text Block verhindern echte Zeilenumbrüche,
     * um den 'VA_FORMAT_STRING_USES_NEWLINE' Fehler zu beheben.
     *
     * @param basketId The UUID of the basket to mock.
     * @return A populated Basket object or null if parsing fails.
     */
    private Basket mockGetBasket(final UUID basketId) {
        try {
            String jsonMock = """
                    { \
                      "basket_id": "%s", \
                      "user_id": "%s", \
                      "total_price": 119.98, \
                      "payment_id": "%s", \
                      "reservation_id": "%s", \
                      "basket_items": [ \
                        { \
                          "amount": 2, \
                          "product": { \
                            "product_id": "%s", \
                            "name": "Test DogFood", \
                            "price": 59.99, \
                            "product_type": "FOOD", \
                            "short_desc": "Lecker Futter", \
                            "description": "Sehr leckeres Hundefutter für Hunde." \
                          } \
                        } \
                      ] \
                    } \
                    """.formatted(
                    basketId.toString(),
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    UUID.randomUUID()
            );

            return objectMapper.readValue(jsonMock, Basket.class);

        } catch (JsonProcessingException e) {
            LOGGER.severe("Fehler beim Erstellen des Mock-Baskets: " + e.getMessage());
            return null;
        }
    }
}