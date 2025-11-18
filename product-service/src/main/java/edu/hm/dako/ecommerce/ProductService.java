package edu.hm.dako.ecommerce;

import edu.hm.dako.ProductServiceApi;
import edu.hm.dako.model.*;
import edu.hm.dako.model.NewProduct;
import edu.hm.dako.model.Product;
import edu.hm.dako.model.ProductList;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.logging.Logger;

/**
 * This class implements the REST endpoints described in the
 * src/main/resources/product-openapi.yaml Open API specification.
 */
@ApplicationScoped
@Transactional
public class ProductService implements ProductServiceApi {

    private static final Logger LOGGER = Logger.getLogger(ProductService.class.getName());

    @Inject
    private DBService dbService;

    // @Override
    // public HelloWorldData helloWorld(final String firstName, final String lastName, final String authorizationHeaderValue) {
     // validateToken(authorizationHeaderValue);

        // TODO implement services
       //  HelloWorldData helloWorldData = new HelloWorldData();

        // set firstname passed by the client as query parameter to the response body
       //  helloWorldData.setFirstName(firstName);
        // set lastname passed by the client as query parameter to the response body
       //  helloWorldData.setLastName(lastName);

        // in case the service needs to persist data, e.g., products, or orders this method contains an example on how
        // to do this.
        // handlePersistenceIfRequired(helloWorldData);

       //  return helloWorldData;
  //   }

    // private void handlePersistenceIfRequired(final HelloWorldData helloWorldData) {
    //     TestEntity testEntity = dbService.createEntity(helloWorldData.getFirstName() + " "
    //             + helloWorldData.getLastName());
    //     LOGGER.info("Wrote Entity to DB with generated ID " + testEntity.getId());

    //    LOGGER.info("So far we have " + dbService.getAllEntitiesFromDB().size() + " entities in the DB");

        // removing an entity dbService.removeEntity(testEntity);
        // getting a specific entity dbService.getEntity(2l);
   // }

    private void validateToken(final String authorizationHeaderValue) {
        LOGGER.info("Trying to validate token " + authorizationHeaderValue);

        /*ApiClient apiClient = new ApiClient();
        apiClient.setBasePath("http://localhost:8081");

        AuthenticationServiceApi authenticationServiceApi = new AuthenticationServiceApi(apiClient);*/

        // extract token fromauthorizationHeaderValue
        // authenticationServiceApi.validate(token); -- once possible
    }

    @Override
    public Product addProduct(NewProduct newProduct, String authorizationHeaderValue) {
        return null;
    }

    @Override
    public ProductList getProducts(String authorizationHeaderValue) {
        return null;
    }
}
