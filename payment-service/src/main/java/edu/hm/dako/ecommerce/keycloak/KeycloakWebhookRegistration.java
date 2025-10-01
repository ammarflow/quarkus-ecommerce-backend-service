package edu.hm.dako.ecommerce.keycloak;

import io.quarkus.runtime.Startup;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.rest.client.inject.RestClient;

import java.io.IOException;
import java.util.logging.Logger;

/**
 * This class registers the payment service at keycloak to recieve events about newly registered users.
 */
@ApplicationScoped
public class KeycloakWebhookRegistration {

    static final Logger LOGGER = Logger.getLogger(KeycloakWebhookRegistration.class.getName());

    @Inject
    private KeycloakOidcClient keycloakOidcClient;

    @RestClient
    private KeycloakClient keycloakClient;

    /**
     * This method registers the payment service webhook endpoint at the Keycloak service so that the payment
     * service is notified whenever a new customer registers at the shop.
     *
     * @throws IOException
     */
    @Startup
    public void registerPaymentService() throws IOException {
        String adminToken = keycloakOidcClient.createToken();

        LOGGER.info("Keycloak admin token: " + adminToken);

        if (keycloakClient.getExistingWebHook("Bearer " + adminToken).stream()
                .filter(whr -> "http://host.docker.internal:8081/keycloak-webhooks".equals(whr.getUrl())
                        && whr.isEnabled()).findFirst().isPresent()) {

            LOGGER.info("Keycloak webhook already registered");
        } else {

            LOGGER.info("Registering Keycloak webhook");

            KeycloakClient.WebhookRegistration webhookRegistrationRequest = new KeycloakClient.WebhookRegistration();

            webhookRegistrationRequest.setEnabled(true);
            webhookRegistrationRequest.setUrl("http://host.docker.internal:8081/keycloak-webhooks");
            webhookRegistrationRequest.setSecret("paymentwebhook");
            webhookRegistrationRequest.setRealm("dako");
            webhookRegistrationRequest.setEventTypes(new String[]{"access.REGISTER"});
            keycloakClient.registerWebHook("Bearer " + adminToken, webhookRegistrationRequest);
        }

    }
}
