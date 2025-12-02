package edu.hm.dako.ecommerce;

import edu.hm.dako.PaymentServiceApi;
import edu.hm.dako.model.*;
//import edu.hm.dako.model.HelloWorldData;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.UUID;
import java.util.logging.Logger;

/**
 * This class implements the REST endpoints described in the
 * src/main/resources/payment-openapi.yaml Open API specification.
 */
@ApplicationScoped
@Transactional
public class PaymentService implements PaymentServiceApi {
    private static final Logger LOGGER = Logger.getLogger(PaymentService.class.getName());

    @Inject
    private DBService dbService;

    /**
     * In Phase 2 wird das noch angepasst.
     *
     * @param body wird noch beschrieben in Phase 2
     *
     * @param authorizationHeaderValue wird noch beschrieben in Phase 2
     */
//    @Override
    public void keycloakWebhook(final String body, final String authorizationHeaderValue) {
        LOGGER.info("webhook: " + body);
    }

//    @Override
//    public HelloWorldData helloWorld(final String firstName, final String lastName, final String authorizationHeaderValue) {
//        validateToken(authorizationHeaderValue);
//
//        // TODO implement services
//        HelloWorldData helloWorldData = new HelloWorldData();
//
//        // set firstname passed by the client as query parameter to the response body
//        helloWorldData.setFirstName(firstName);
//        // set lastname passed by the client as query parameter to the response body
//        helloWorldData.setLastName(lastName);
//
//        // in case the service needs to persist data, e.g., products, or orders this method contains an example on how
//        // to do this.
//        handlePersistenceIfRequired(helloWorldData);
//
//        return helloWorldData;
//    }

//    private void handlePersistenceIfRequired(final HelloWorldData helloWorldData) {
//        TestEntity testEntity = dbService.createEntity(helloWorldData.getFirstName() + " "
//                + helloWorldData.getLastName());

//        LOGGER.info("Wrote Entity to DB with generated ID " + testEntity.getId());
//
//        LOGGER.info("So far we have " + dbService.getAllEntitiesFromDB().size() + " entities in the DB");
//
//        // removing an entity dbService.removeEntity(testEntity);
//        // getting a specific entity dbService.getEntity(2l);
//    }
//
    private void validateToken(final String authorizationHeaderValue) {
        LOGGER.info("Need to validate token " + authorizationHeaderValue);
    }

    @Override
    public void cancelPayment(UUID orderId, String authorizationHeaderValue) {

    }

    @Override
    public void createPayment(Payment payment, String authorizationHeaderValue) {

    }

    @Override
    public Balance getBalance(String authorizationHeaderValue) {
        return null;
    }

    @Override
    public KeycloakWebhook201Response keycloakWebhook(UserRegistration userRegistration, String authorizationHeaderValue) {
        return null;
    }

    @Override
    public Payment updatePayment(UUID paymentId, UpdatePaymentRequest updatePaymentRequest, String authorizationHeaderValue) {
        return null;
    }

}
