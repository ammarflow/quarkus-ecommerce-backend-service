package edu.hm.dako.ecommerce;

import edu.hm.dako.CheckoutServiceApi;
import edu.hm.dako.model.Cart;
import edu.hm.dako.model.CheckoutResultData;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.UUID;
import java.util.logging.Logger;

/**
 * This class implements the REST endpoints described in the
 * src/main/resources/checkout-openapi.yaml Open API specification.
 */
@ApplicationScoped
@Transactional
public class CheckoutService implements CheckoutServiceApi {

    private static final Logger LOGGER = Logger.getLogger(CheckoutService.class.getName());

    @Inject
    private KafkaService kafkaService;

    @Inject
    private DBService dbService;

    // @Override
    // public HelloWorldData helloWorld(final String firstName, final String lastName, final String authorizationHeaderValue) {
    // validateToken(authorizationHeaderValue);

    //  TODO implement services
    //  HelloWorldData helloWorldData = new HelloWorldData();

    //  set firstname passed by the client as query parameter to the response body
    //    helloWorldData.setFirstName(firstName);
    //  set lastname passed by the client as query parameter to the response body
    //     helloWorldData.setLastName(lastName);

    //  handlePersistenceIfRequired(helloWorldData);

    //  sendMessage(helloWorldData);

    //  return helloWorldData;
//   }

    private void validateToken(final String authorizationHeaderValue) {
        // ApiClient apiClient = new ApiClient();
        // apiClient.setBasePath("http://localhost:8081");
        // AuthenticationServiceApi authenticationServiceApi = new AuthenticationServiceApi(apiClient);

        LOGGER.info("Need to validate token " + authorizationHeaderValue);
        // extract token fromauthorizationHeaderValue
        //authenticationServiceApi.validate(token); -- once possible
    }

    @Override
    public CheckoutResultData getCheckoutResultData(UUID orderId, String authorizationHeaderValue) {
        return null;
    }

    @Override
    public CheckoutResultData initiateCheckout(Cart cart, String authorizationHeaderValue) {
        return null;
    }

// private void handlePersistenceIfRequired(final HelloWorldData helloWorldData) {
    // TestEntity testEntity = dbService.createEntity(helloWorldData.getFirstName() + " "
    //        + helloWorldData.getLastName());

    // LOGGER.info("Wrote Entity to DB with generated ID " + testEntity.getId());

    // LOGGER.info("So far we have " + dbService.getAllEntitiesFromDB().size() + " entities in the DB");

    // removing an entity dbService.removeEntity(testEntity);
    // getting a specific entity dbService.getEntity(2l);
// }

// private void sendMessage(final HelloWorldData helloWorldData) {
    // try {
    //    kafkaService.publishEvent(helloWorldData);
    // } catch (JsonProcessingException e) {
    //    LOGGER.log(Level.SEVERE, "Could not publish cloud event " + e.getMessage(), e);
    // }
}
