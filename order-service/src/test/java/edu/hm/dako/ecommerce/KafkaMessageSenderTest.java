package edu.hm.dako.ecommerce;

import edu.hm.dako.checkout.model.BasketEvent;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Disabled;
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
        event.setBasketId(UUID.fromString("61f0c404-5cb3-11e7-907b-a6006ad3dba0"));
        event.setEventType("BASKET_CREATED");
        kafkaService.publishEvent(someData);
        kafkaService.publishEvent(event);

        // The Quarkus Test framework will automatically start the Order Service in the background,
        // so we need to wait a bit to ensure the message
        // is received by the KafkaMessageConsumer class before the test ends
        // and the application is shut down.
        Thread.sleep(5000);
    }

}
