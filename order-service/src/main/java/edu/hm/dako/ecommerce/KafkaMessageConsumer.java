package edu.hm.dako.ecommerce;

import io.smallrye.reactive.messaging.ce.IncomingCloudEventMetadata;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.eclipse.microprofile.reactive.messaging.Message;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.logging.Level;
import java.util.logging.Logger;

@ApplicationScoped
public class KafkaMessageConsumer {

    private static final Logger LOGGER = Logger.getLogger(KafkaMessageConsumer.class.getName());

    @Incoming("orders")
    public CompletionStage<Void> process(Message<String> messageData) {
        IncomingCloudEventMetadata<String> cloudEventMetadata = messageData.getMetadata(IncomingCloudEventMetadata.class)
                .orElseThrow(() -> new IllegalArgumentException("Expected a Cloud Event"));

        LOGGER.log(Level.INFO, () -> String.format("Received Cloud Events (spec-version: %s): source:  '%s', type: '%s', subject: '%s', data: '%s' ",
                cloudEventMetadata.getSpecVersion(),
                cloudEventMetadata.getSource(),
                cloudEventMetadata.getType(),
                cloudEventMetadata.getSubject().orElse("no subject"),
                cloudEventMetadata.getData()));

        return CompletableFuture.completedFuture(null);
    }
}
