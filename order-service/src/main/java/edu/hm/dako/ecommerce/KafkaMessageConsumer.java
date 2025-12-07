package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.hm.dako.ApiException;
import edu.hm.dako.checkout.CheckoutServiceApi;
import edu.hm.dako.checkout.model.Basket;
import edu.hm.dako.product.ProductServiceApi;
import io.smallrye.reactive.messaging.annotations.Blocking;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.reactive.messaging.Incoming;

import java.util.UUID;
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

    @Inject
    private ApiClientsFactory apiClientsFactory;

//    private final CheckoutServiceApi checkoutServiceApi;
//    private final PaymentServiceApi paymentServiceApi;
//    private final ProductServiceApi productServiceApi;
//
//    {
//        this.checkoutServiceApi = new CheckoutServiceApi(apiClientsFactory.getApiClient("http://localhost:8083"));
//        this.paymentServiceApi = new PaymentServiceApi(apiClientsFactory.getApiClient("http://localhost:8081"));
//        this.productServiceApi = new ProductServiceApi(apiClientsFactory.getApiClient("http://localhost:8082"));
//    }

    // ------------------------------------------------------------------------

    @Blocking
    @Incoming("orders")
    public void process(final String messageData) {
        // ... (Logik zur Verarbeitung des Kafka Events) ...

        String rawId = messageData.replace("\"", "");
        UUID basketId;
        try {
            basketId = UUID.fromString(rawId);
        } catch (IllegalArgumentException e) {
            LOGGER.severe("Error: Received ID is not a valid UUID: " + rawId);
            return;
        }

//        try {
//            String serviceToken = keycloakOidcClient.createToken("admin", "admin");
//
//            // RUFEN den manuell erstellten Client auf (ersetzt die @Inject-Client-Felder)
//            Basket basketData = checkoutServiceApi.getBasketData(
//                    basketId.toString(),
//                    "Bearer " + serviceToken
//            );
//
//            // Wir leiten die individuellen Clients an den OrderService weiter,
//            // damit dieser die Saga-Schritte durchführen kann.
//            orderService.handleNewOrder(basketData, serviceToken, paymentServiceApi, productServiceApi);
//
//        } catch (Exception e) {
//            LOGGER.severe("Error processing Basket " + basketId + ": " + e.getMessage());
//        }
    }
}