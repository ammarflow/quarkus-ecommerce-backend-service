package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;

/**
 * This class is responsible for sending messages to the orders event channel in kafka.
 */
@ApplicationScoped
public class KafkaService {

    /**
     * An emitter to publish messages to the orders event channel.
     */
    @Inject
    @Channel("orders-out")
    private Emitter<String> emitter;

    /**
     * An objectMapper to translate Java objects to JSON messages.
     */
    @Inject
    private ObjectMapper objectMapper;

    /**
     * This method publishes a cloud event containing the provided data to the orders event channel.
     *
     * @param data The data that should be published to the orders channel
     */
    public void publishEvent(final Object data) throws JsonProcessingException, InterruptedException {
        String jsonDataForTransmission = objectMapper.writeValueAsString(data);
        emitter.send(jsonDataForTransmission);
    }
}
