package edu.hm.dako.ecommerce;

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

    public void publishCloudEvent(String data) {
        OutgoingCloudEventMetadata<Object> cloudEventMetadata = OutgoingCloudEventMetadata.builder()
                .withId("id-" + data)
                .withType("orders")
                .withSource(URI.create("http://localhost:8083"))
                .withSubject("order-message").build();

        emitter.send(Message.of(data).addMetadata(cloudEventMetadata));
    }
}
