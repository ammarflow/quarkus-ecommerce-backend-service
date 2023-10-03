package edu.hm.dako.ecommerce;

import edu.hm.dako.ProductServiceApi;
import edu.hm.dako.model.HelloWorldData;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.SecurityContext;

import java.util.List;
import java.util.logging.Logger;

@Transactional
public class ProductService implements ProductServiceApi {

    private static final Logger LOGGER = Logger.getLogger(ProductService.class.getName());

    @Inject
    private DBService dbService;

    @Override
    public List<HelloWorldData> helloWorld(String firstname, String lastname, SecurityContext securityContext) {
        // TODO implement services
        HelloWorldData helloWorldData = new HelloWorldData();

        // set firstname passed by the client as query parameter to the response body
        helloWorldData.setFirstName(firstname);
        // set lastname passed by the client as query parameter to the response body
        helloWorldData.setLastName(lastname);

        // in case the service needs to persist data, e.g., products, or orders this method contains an example on how
        // to do this.
        handlePersistenceIfRequired(helloWorldData);

        return List.of(helloWorldData);
    }

    private void handlePersistenceIfRequired(HelloWorldData helloWorldData) {
        TestEntity testEntity = dbService.createEntity(helloWorldData.getFirstName() + " "
                + helloWorldData.getLastName());

        LOGGER.info("Wrote Entity to DB with generated ID " + testEntity.getId());

        LOGGER.info("So far we have " + dbService.getAllEntitiesFromDB().size() + " entities in the DB");

        // removing an entity dbService.removeEntity(testEntity);
        // getting a specific entity dbService.getEntity(2l);

    }

}
