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

@ApplicationScoped
public class KafkaService {

    @Inject
    @Channel("orders")
    Emitter<String> emitter;

    @Inject
    private ObjectMapper objectMapper;

    public void publishCloudEvent(final HelloWorldData helloWorldData) throws JsonProcessingException {
        OutgoingCloudEventMetadata<Object> cloudEventMetadata = OutgoingCloudEventMetadata.builder()
                .withType("orders")
                .withSource(URI.create("http://localhost:8083"))
                .withSubject("order-message").build();

        String jsonDataForTransmission = objectMapper.writeValueAsString(helloWorldData);
        emitter.send(Message.of(jsonDataForTransmission).addMetadata(cloudEventMetadata));
    }
}
