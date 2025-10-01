package edu.hm.dako.ecommerce.keycloak;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

import java.util.List;

@Path("/realms/dako/webhooks")
@RegisterRestClient(baseUri = "http://localhost:18180")
public interface KeycloakClient {

    @POST
    void registerWebHook(@HeaderParam("Authorization") String authHeader, WebhookRegistration webhookRegistrationRequest);

    @GET
    @Consumes("application/json")
    List<WebhookRegistration> getExistingWebHook(@HeaderParam("Authorization") String authHeader);

    class WebhookRegistration {
        @JsonProperty
        String id;
        @JsonProperty
        boolean enabled;
        @JsonProperty
        String url;
        @JsonProperty
        String secret;
        @JsonProperty
        String realm;
        @JsonProperty
        String[] eventTypes;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url;
        }

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public String getRealm() {
            return realm;
        }

        public void setRealm(String realm) {
            this.realm = realm;
        }

        public String[] getEventTypes() {
            return eventTypes;
        }

        public void setEventTypes(String[] eventTypes) {
            this.eventTypes = eventTypes;
        }
    }
}
