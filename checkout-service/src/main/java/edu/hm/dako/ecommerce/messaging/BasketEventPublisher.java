package edu.hm.dako.ecommerce.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import edu.hm.dako.model.BasketEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.UUID;
import java.util.logging.Logger;

/**
 * Publishes basket-related events to Kafka.
 */
@ApplicationScoped
public class BasketEventPublisher {

    private static final Logger LOGGER = Logger.getLogger(BasketEventPublisher.class.getName());

    @Inject
    private KafkaService kafkaService;

    /**
     * Publishes a "BASKET_CREATED" event for the given basket id.
     *
     * @param basketId basket id to publish (must not be null)
     * @throws BasketPublishException if publishing fails or basketId is null
     */
    public void publishBasketEvent(final UUID basketId) throws BasketPublishException {
        if (basketId == null) {
            throw new BasketPublishException("basketId must not be null");
        }

        final BasketEvent event = new BasketEvent();
        event.setBasketId(basketId);
        event.setEventType("BASKET_CREATED");

        try {
            kafkaService.publishEvent(event);
            LOGGER.info("BasketEvent published, basketId=" + basketId);
        } catch (JsonProcessingException e) {
            throw new BasketPublishException("Could not publish basket event, basketId=" + basketId, e);
        }
    }
}