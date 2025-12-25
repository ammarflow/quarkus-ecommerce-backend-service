package edu.hm.dako.ecommerce;

import edu.hm.dako.checkout.model.BasketEvent;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.util.UUID;

/**
 * This class tests sending messages to the Kafka message broker,
 * therefore it will only succeed when the message broker is running.
 * In case running these tests via IntelliJ causes issues, you can try to run them via Maven:
 * mvnw -pl order-service -Dtest=KafkaMessageSenderTest -DrunDisabledTests=true test
 */
@QuarkusTest
@EnabledIfSystemProperty(named = "runDisabledTests", matches = "true")
public class KafkaMessageSenderTest {

    @Inject
    private KafkaService kafkaService;

    /**
     * Test sending a message from Checkout Service to Order Service
     */
    @Test
    public void testSendingMessage() throws Exception {
        // Simulate sending a message from Checkout Service to Order Service
        String someData = "TestData";
        BasketEvent event = new BasketEvent();
        event.setBasketId(UUID.fromString("ca82e00e-fd23-48a6-9723-5cd63b6fd6db"));
        event.setEventType("BASKET_CREATED");
        kafkaService.publishEvent(someData);
        kafkaService.publishEvent(event);

        // The Quarkus Test framework will automatically start the Order Service in the background,
        // so we need to wait a bit to ensure the message
        // is received by the KafkaMessageConsumer class before the test ends
        // and the application is shut down.
        Thread.sleep(10000);
    }

}
//package edu.hm.dako.ecommerce;
//
//import edu.hm.dako.checkout.model.BasketEvent;
//import edu.hm.dako.ecommerce.messaging.KafkaService;
//import io.quarkus.test.junit.QuarkusTest;
//import jakarta.inject.Inject;
//import jakarta.persistence.EntityManager;
//import jakarta.transaction.Transactional;
//import org.junit.jupiter.api.Assertions;
//import org.junit.jupiter.api.Test;
//
//import java.util.UUID;
//import java.util.concurrent.TimeUnit;
//
//import static org.awaitility.Awaitility.await;
//
//@QuarkusTest
//public class KafkaMessageSenderTest {
//
//    @Inject
//    KafkaService kafkaService;
//
//    @Inject
//    DBService dbService;
//
//    @Test
//    public void testFullOrderWorkflow() throws Exception {
//        // 1. Setup: Wir simulieren ein Event, wie es vom Checkout-Service kommt
//        UUID testBasketId = UUID.fromString("ca82e00e-fd23-48a6-9723-5cd63b6fd6db"); // Muss im Checkout existieren!
//
//        BasketEvent event = new BasketEvent();
//        event.setBasketId(testBasketId);
//        event.setEventType("BASKET_CREATED");
//
//        // 2. Sende Event an Kafka (simuliert Checkout)
//        System.out.println("Sending Kafka Event: " + event);
//        kafkaService.publishEvent(event);
//
//        // 3. Warten & Prüfen: Hat der OrderService das verarbeitet und eine Order angelegt?
//        // Awaitility wartet bis zu 10 Sekunden, ob die Bedingung wahr wird
//        await().atMost(10, TimeUnit.SECONDS).until(() -> {
//            // Wir prüfen direkt in der DB, ob eine Order für diesen Basket existiert
//            return dbService.existsByBasketId(testBasketId);
//        });
//
//        // Wenn wir hier ankommen, war der Test erfolgreich!
//        Assertions.assertTrue(dbService.existsByBasketId(testBasketId), "Order wurde nicht erstellt!");
//    }
//}
