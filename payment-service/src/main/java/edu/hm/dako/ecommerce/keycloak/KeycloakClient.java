package edu.hm.dako.ecommerce.keycloak;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.ws.rs.*;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

import java.util.List;

/**
 * This interface is used to register a webhook at keycloak.
 **/
@Path("/realms/dako/webhooks")
@RegisterRestClient(baseUri = "http://localhost:18180")
public interface KeycloakClient {

    /**
     * Register a webhook at keycloak.
     *
     * @param authHeader                 - a token that authorizes the request.
     * @param webhookRegistrationRequest - the request that contains the webhook information.
     */
    @POST
    void registerWebHook(@HeaderParam("Authorization") String authHeader, WebhookRegistration webhookRegistrationRequest);

    /**
     * Get all existing webhooks.
     *
     * @param authHeader - a token that authorizes the request.
     * @return - a list of existing webhooks.
     */
    @GET
    @Consumes("application/json")
    List<WebhookRegistration> getExistingWebHook(@HeaderParam("Authorization") String authHeader);

    /**
     * This class represents a webhook registration request.
     */
    class WebhookRegistration {
        @JsonProperty
        private String id;
        @JsonProperty
        private boolean enabled;
        @JsonProperty
        private String url;
        @JsonProperty
        private String secret;
        @JsonProperty
        private String realm;
        @JsonProperty
        private String[] eventTypes;

        public String getId() {
            return id;
        }

        public void setId(final String id) {
            this.id = id;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(final boolean enabled) {
            this.enabled = enabled;
        }

        public String getUrl() {
            return url;
        }

        public void setUrl(final String url) {
            this.url = url;
        }

        public String getSecret() {
            return secret;
        }

        public void setSecret(final String secret) {
            this.secret = secret;
        }

        public String getRealm() {
            return realm;
        }

        public void setRealm(final String realm) {
            this.realm = realm;
        }

        /**
         * Get the event types that should be registered for this webhook.
         * @return - array of event types
         */
        public String[] getEventTypes() {
            if (eventTypes == null) {
                return new String[0];
            } else {
                return eventTypes.clone();
            }
        }

        /**
         * Set the event types that should be registered for this webhook.
         * @param eventTypes - array of event types
         */
        public void setEventTypes(final String... eventTypes) {
            if (eventTypes != null) {
                this.eventTypes = eventTypes.clone();
            }
        }
    }
}
