package edu.hm.dako.ecommerce;

import edu.hm.dako.ProductServiceApi;
import edu.hm.dako.model.HelloWorldData;
import jakarta.ws.rs.core.SecurityContext;

import java.util.List;

public class ProductService implements ProductServiceApi {


    @Override
    public List<HelloWorldData> helloWorld(Integer xDakoTeamId, SecurityContext securityContext) {
        // TODO implement services
        return List.of(new HelloWorldData());
    }
}
