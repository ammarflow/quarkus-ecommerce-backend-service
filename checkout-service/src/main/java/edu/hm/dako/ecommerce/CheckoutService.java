package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.core.JsonProcessingException;
import edu.hm.dako.CheckoutServiceApi;
import edu.hm.dako.model.Basket;
import edu.hm.dako.model.Cart;
import edu.hm.dako.model.Problem;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * This class implements the REST endpoints described in the
 * src/main/resources/checkout-openapi.yaml Open API specification.
 */
@ApplicationScoped
public class CheckoutService implements CheckoutServiceApi {

    private static final Logger LOGGER = Logger.getLogger(CheckoutService.class.getName());

    @Inject
    private SecurityIdentity identity;

    @Inject
    private KafkaService kafkaService;

    @Inject
    private DBService dbService;

    private void validateToken(final String authorizationHeaderValue) {
        // Hier Hilfsmethoden anwenden und davor authorizationHeaderValue kontrollieren!

        LOGGER.info("Need to validate token " + authorizationHeaderValue);
    }

    @Override
    public Basket getBasketData(UUID orderId, String authorizationHeaderValue) {
        validateToken(authorizationHeaderValue);
        return null;
    }

    @Transactional
    @Override
    public Basket initiateCheckout(Cart cart, String authorizationHeaderValue) {
        // 1. Token validieren (Durch die Hilfsmethoden unten und davor Bearer-Token Vergleich mit ungleich null etc.)

        // 2. Neue Leere Datenbankzeile aufmachen (em.persist)

        // 3. Reservierung durchführen (Setter)

        // 4. Payment durchführen (Setter)

        // 5. KafkaService -> OrderService

        return null;
    }

    // Authentifizierung

    private boolean verifyThatUserIsLoggedIn() throws WebApplicationException {
        return identity != null && !identity.isAnonymous() && identity.getPrincipal().getName() != null;
    }

    // Autorisierung
    private boolean verifyThatUserIsInRole(final String roleName) {
        return verifyThatUserIsLoggedIn() && identity.hasRole(roleName);
    }

    private void throwProblem(int status, String title, String detail) {
        Problem problem = new Problem();
        problem.setStatus(status);
        problem.setTitle(title);
        problem.setDetail(detail);
        problem.setInstance("http://localhost:8083/");
        throw new WebApplicationException(detail, Response.status(status).entity(problem).build());
    }

// private void handlePersistenceIfRequired(final HelloWorldData helloWorldData) {
    // BasketEntity basketEntity = dbService.createEntity(helloWorldData.getFirstName() + " "
    //        + helloWorldData.getLastName());

    // LOGGER.info("Wrote Entity to DB with generated ID " + basketEntity.getId());

    // LOGGER.info("So far we have " + dbService.getAllEntitiesFromDB().size() + " entities in the DB");

    // removing an entity dbService.removeEntity(basketEntity);
    // getting a specific entity dbService.getEntity(2l);
// }
    private void sendMessage(final UUID basketId) {
        Map<String, Object> event = new HashMap<>();
        event.put("basketId", basketId);
        event.put("eventType", "created");
        try {
            kafkaService.publishEvent(event);
        } catch (JsonProcessingException e) {
            LOGGER.log(Level.SEVERE, "Could not publish cloud event " + e.getMessage(), e);
        }
    }
}
