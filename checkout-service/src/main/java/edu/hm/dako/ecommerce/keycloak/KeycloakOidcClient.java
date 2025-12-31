package edu.hm.dako.ecommerce.keycloak;

import io.quarkus.oidc.client.OidcClient;
import io.quarkus.oidc.client.OidcClientConfig;
import io.quarkus.oidc.client.OidcClients;
import io.quarkus.oidc.client.Tokens;
import io.quarkus.oidc.client.runtime.TokensHelper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.io.IOException;
import java.util.logging.Logger;

/**
 * This client can be used to receive tokens for a service client.
 */
@ApplicationScoped
public class KeycloakOidcClient {

    private static final Logger LOGGER = Logger.getLogger(KeycloakOidcClient.class.getName());

    @ConfigProperty(name = "quarkus.oidc.auth-server-url")
    private String keycloakServerUrl;
    @ConfigProperty(name = "quarkus.oidc.client-id")
    private String keycloakClientId;
    @ConfigProperty(name = "quarkus.oidc.credentials.secret")
    private String keycloakClientSecret;
    @Inject
    private OidcClients oidcClients;

    /**
     * Creates an access token using the client_credentials (CLIENT) grant.
     *
     * @return access token for this service client
     */
    public String createClientToken() throws IOException {
        OidcClientConfig cfg = new OidcClientConfig();
        cfg.setId("myclient");
        cfg.setAuthServerUrl(keycloakServerUrl);
        cfg.setClientId(keycloakClientId);
        cfg.getCredentials().setSecret(keycloakClientSecret);
        cfg.getGrant().setType(OidcClientConfig.Grant.Type.CLIENT);

        try (OidcClient client = oidcClients.newClient(cfg)
                .subscribeAsCompletionStage()
                .toCompletableFuture().join()) {

            TokensHelper tokenHelper = new TokensHelper();
            Tokens tokens = tokenHelper.getTokens(client)
                    .subscribeAsCompletionStage()
                    .toCompletableFuture().join();

            LOGGER.fine("Successfully obtained client token for clientId=" + keycloakClientId);
            return tokens.getAccessToken();
        }
    }
}
