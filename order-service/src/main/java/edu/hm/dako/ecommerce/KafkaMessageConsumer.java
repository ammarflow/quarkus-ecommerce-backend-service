package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.hm.dako.checkout.model.HelloWorldData;
import io.smallrye.reactive.messaging.annotations.Blocking;
import io.smallrye.reactive.messaging.ce.IncomingCloudEventMetadata;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.eclipse.microprofile.reactive.messaging.Message;

import java.util.concurrent.CompletionStage;
import java.util.logging.Level;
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

    /**
     * This method is called whenever a new message is available in the Kafka message broker.
     *
     * @param messageData - the message data that was received from the Kafka message broker.
     * @return - Void (no return value)
     * @throws JsonProcessingException - in case the data could not be parsed.
     */
    @Blocking
    @Incoming("orders")
    public CompletionStage<Void> process(final Message<String> messageData) throws JsonProcessingException {
        // get cloud-event data from message data
        IncomingCloudEventMetadata<String> cloudEventMetadata = messageData.getMetadata(IncomingCloudEventMetadata.class)
                .orElseThrow(() -> new IllegalArgumentException("Expected a Cloud Event"));

        LOGGER.log(Level.INFO, () -> String.format("Received Cloud Events (spec-version: %s): source:  '%s', type: '%s', subject: '%s', data: '%s' ",
                cloudEventMetadata.getSpecVersion(),
                cloudEventMetadata.getSource(),
                cloudEventMetadata.getType(),
                cloudEventMetadata.getSubject().orElse("no subject"),
                cloudEventMetadata.getData()));

        // parse data object from cloud event - necessary if MDA is used, not when EDA is used
        HelloWorldData checkoutHelloWorldData = objectMapper.readValue(cloudEventMetadata.getData(), HelloWorldData.class);

        LOGGER.info("Successfully parsed data received from Checkout " + checkoutHelloWorldData);

        // Create Entity if DB Persistence should be used
        dbService.createEntity(cloudEventMetadata.getData());

        return messageData.ack();
    }
}
