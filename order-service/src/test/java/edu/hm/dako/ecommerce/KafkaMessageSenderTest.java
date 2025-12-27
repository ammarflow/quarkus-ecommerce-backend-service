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
//import io.quarkus.test.junit.QuarkusTest;
//import jakarta.inject.Inject;
//import org.junit.jupiter.api.Assertions;
//import org.junit.jupiter.api.Test;
//
//import java.util.UUID;
//import java.util.concurrent.TimeUnit;
//
//import static org.awaitility.Awaitility.await;
//
///**
// * Integration test to verify the flow from Kafka event to database persistence.
// * Requires a running Kafka broker (provided automatically by Quarkus Dev Services).
// */
//@QuarkusTest
//public class KafkaMessageSenderTest {
//
//    @Inject
//    KafkaService kafkaService;
//
//    @Inject
//    DBService dbService;
//
//    /**
//     * Tests if an incoming BasketEvent correctly triggers order creation in the database.
//     */
//    @Test
//    public void testOrderCreationFromKafkaEvent() throws Exception {
//        // 1. Setup a unique basket ID for this test
//        UUID testBasketId = UUID.randomUUID();
//
//        // 2. Prepare the BasketEvent as defined in checkout-openapi.yaml
//        BasketEvent event = new BasketEvent();
//        event.setBasketId(testBasketId);
//        event.setEventType("BASKET_CREATED");
//
//        // 3. Publish the event via Kafka
//        kafkaService.publishEvent(event);
//
//        // 4. Use Awaitility to wait for the asynchronous consumer to finish.
//        // The OrderService will try to call the Checkout-Service via REST.
//        // If the Checkout-Service is not running, this might fail unless mocked.
//        await().atMost(10, TimeUnit.SECONDS).until(() -> {
//            return dbService.existsByBasketId(testBasketId);
//        });
//
//        // 5. Final validation
//        OrderEntity createdOrder = dbService.findOrderByOrderId(testBasketId);
//        Assertions.assertNotNull(createdOrder, "The order should be persisted in the database.");
//        Assertions.assertEquals(testBasketId, createdOrder.getBasketId(), "Basket ID must match.");
//    }
//}