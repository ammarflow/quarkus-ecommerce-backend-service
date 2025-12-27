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
import java.util.Map;

/**
 * This client can be used to receive tokens for a given user.
 */
@ApplicationScoped
public class KeycloakOidcClient {
    @ConfigProperty(name = "quarkus.oidc.auth-server-url")
    private String keycloakServerUrl;
    @ConfigProperty(name = "quarkus.oidc.client-id")
    private String keycloakClientId;
    @ConfigProperty(name = "quarkus.oidc.credentials.secret")
    private String keycloakClientSecret;
    @Inject
    private OidcClients oidcClients;

    /**
     * Creates an access token for a given username and password combination.
     *
     * @param user     - the user for which the access token should be created.
     * @param password - the password of the user.
     * @return - an access token for the user.
     */
    public String createToken(final String user, final String password) throws IOException {
        OidcClientConfig cfg = new OidcClientConfig();
        cfg.setId("myclient");
        cfg.setAuthServerUrl(keycloakServerUrl);
        cfg.setClientId(keycloakClientId);
        cfg.getCredentials().setSecret(keycloakClientSecret);
        cfg.getGrant().setType(OidcClientConfig.Grant.Type.PASSWORD);
        cfg.setGrantOptions(Map.of("password",
                Map.of("username", user, "password", password)));
        try (OidcClient client = oidcClients.newClient(cfg).subscribeAsCompletionStage().toCompletableFuture().join()) {
            TokensHelper tokenHelper = new TokensHelper();
            Tokens tokens = tokenHelper.getTokens(client).subscribeAsCompletionStage().toCompletableFuture().join();

            return tokens.getAccessToken();
        }
    }
}
