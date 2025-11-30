package edu.hm.dako.ecommerce;

import edu.hm.dako.OrderServiceApi;
// import edu.hm.dako.model.HelloWorldData;
import edu.hm.dako.model.*;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;

import java.util.logging.Logger;

/**
 * This class implements the REST endpoints described in the
 * src/main/resources/order-openapi.yaml Open API specification.
 */
@ApplicationScoped
@Transactional
public class OrderService implements OrderServiceApi {
    private static final Logger LOGGER = Logger.getLogger(OrderService.class.getName());

    @Inject
    private DBService dbService;

    @Inject
    private SecurityIdentity identity;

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
//
//        LOGGER.info("Wrote Entity to DB with generated ID " + testEntity.getId());
//
//        LOGGER.info("So far we have " + dbService.getAllEntitiesFromDB().size() + " entities in the DB");
//
//        // removing an entity dbService.removeEntity(testEntity);
//        // getting a specific entity dbService.getEntity(2l);
//    }

    private boolean verifyThatUserIsLoggedIn() throws WebApplicationException {
        return identity != null && !identity.isAnonymous() && identity.getPrincipal().getName() != null;
    }

    private boolean verifyThatUserIsInRole(final String roleName) {
        return verifyThatUserIsLoggedIn() && identity.hasRole(roleName);
    }

    @Override
    public void cancelOrder(String orderId, String authorizationHeaderValue) {

    }

    @Override
    public GetOrders200Response getOrders(String authorizationHeaderValue) {
        return null;
    }
}
