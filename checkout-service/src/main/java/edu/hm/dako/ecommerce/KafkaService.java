package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.hm.dako.model.HelloWorldData;
import io.smallrye.reactive.messaging.ce.OutgoingCloudEventMetadata;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;
import org.eclipse.microprofile.reactive.messaging.Message;

import java.net.URI;

/**
 * This class is responsible for sending messages to the orders event channel in kafka.
 */
@ApplicationScoped
public class KafkaService {

    /**
     * An emitter to publish messages to the orders event channel.
     */
    @Inject
    @Channel("orders")
    private Emitter<String> emitter;

    /**
     * An objectMapper to translate Java objects to JSON messages.
     */
    @Inject
    private ObjectMapper objectMapper;

    /**
     * This method publishes a cloud event containing the provided data to the orders event channel.
     *
     * @param helloWorldData The data that should be published to the orders channel
     */
    public void publishCloudEvent(final HelloWorldData helloWorldData) throws JsonProcessingException {
        OutgoingCloudEventMetadata<Object> cloudEventMetadata = OutgoingCloudEventMetadata.builder()
                .withType("orders")
                .withSource(URI.create("http://localhost:8083"))
                .withSubject("order-message").build();

        String jsonDataForTransmission = objectMapper.writeValueAsString(helloWorldData);
        emitter.send(Message.of(jsonDataForTransmission).addMetadata(cloudEventMetadata));
    }
}
