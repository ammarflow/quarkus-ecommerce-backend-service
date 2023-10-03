package edu.hm.dako.ecommerce;

import edu.hm.dako.ApiClient;
import edu.hm.dako.CheckoutServiceApi;
import edu.hm.dako.authentication.AuthenticationServiceApi;
import edu.hm.dako.model.HelloWorldData;
import jakarta.ws.rs.core.SecurityContext;

public class CheckoutService implements CheckoutServiceApi {

    @Override
    public HelloWorldData helloWorld(String firstName, String lastName, String authorizationHeaderValue) {
        validateToken(authorizationHeaderValue);

        // TODO implement services
        HelloWorldData helloWorldData = new HelloWorldData();

        // set firstname passed by the client as query parameter to the response body
        helloWorldData.setFirstName(firstName);
        // set lastname passed by the client as query parameter to the response body
        helloWorldData.setLastName(lastName);

        return helloWorldData;
    }

    private void validateToken(String authorizationHeaderValue) {
        ApiClient apiClient = new ApiClient();
        apiClient.setBasePath("http://localhost:8081");

        AuthenticationServiceApi authenticationServiceApi = new AuthenticationServiceApi(apiClient);
        // extract token fromauthorizationHeaderValue
        //authenticationServiceApi.validate(token); -- once possible
    }
}
