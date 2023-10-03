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
    public List<HelloWorldData> helloWorld(Integer xDakoTeamId, SecurityContext securityContext) {
        // TODO implement services
        TestEntity testEntity = dbService.createEntity("Persist Entity");

        LOGGER.info("Wrote Entity to DB with generated ID " + testEntity.getId());

        LOGGER.info("So far we have " + dbService.getAllEntitiesFromDB().size() + " entities in the DB");

        // removing an entity dbService.removeEntity(testEntity);
        // getting a specific entity dbService.getEntity(2l);
        return List.of(new HelloWorldData());
    }
}
