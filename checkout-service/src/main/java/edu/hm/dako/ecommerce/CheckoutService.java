package edu.hm.dako.ecommerce;

import edu.hm.dako.CheckoutServiceApi;
import edu.hm.dako.model.HelloWorldData;
import jakarta.ws.rs.core.SecurityContext;

import java.util.List;

public class CheckoutService implements CheckoutServiceApi {

    @Override
    public List<HelloWorldData> helloWorld(String firstname, String lastname, SecurityContext securityContext) {
        // TODO implement services
        HelloWorldData helloWorldData = new HelloWorldData();

        // set firstname passed by the client as query parameter to the response body
        helloWorldData.setFirstName(firstname);
        // set lastname passed by the client as query parameter to the response body
        helloWorldData.setLastName(lastname);

        return List.of(helloWorldData);
    }
}
