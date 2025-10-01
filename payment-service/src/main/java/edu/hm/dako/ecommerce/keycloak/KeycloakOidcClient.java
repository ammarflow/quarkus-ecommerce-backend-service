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
//import java.util.Map;

/**
 * This client can be used to receive tokens for a given user.
 */
@ApplicationScoped
public class KeycloakOidcClient {

    @ConfigProperty(name = "keycloak.admin.client-id")
    private String keycloakAdminClientId;
    @ConfigProperty(name = "keycloak.admin.user")
    private String keycloakAdminUsername;
    @ConfigProperty(name = "keycloak.admin.password")
    private String keycloakAdminPassword;

    @Inject
    private OidcClients oidcClients;

    /**
     * Creates an access token for a given client.
     *
     * @return - an access token for the client.
     */
    public String createToken() throws IOException {
        OidcClientConfig cfg = new OidcClientConfig();
        cfg.setId("myclient");
        cfg.setAuthServerUrl("http://localhost:18180/realms/master");
        cfg.setClientId(keycloakAdminClientId);
        cfg.getGrant().setType(OidcClientConfig.Grant.Type.PASSWORD);
        // drunter müsste raus beim client-grant
        cfg.setGrantOptions(Map.of("password",
                Map.of("username", keycloakAdminUsername, "password", keycloakAdminPassword)));
        //bis hier
        try (OidcClient client = oidcClients.newClient(cfg).subscribeAsCompletionStage().toCompletableFuture().join()) {
            TokensHelper tokenHelper = new TokensHelper();
            Tokens tokens = tokenHelper.getTokens(client).subscribeAsCompletionStage().toCompletableFuture().join();

            return tokens.getAccessToken();
        }
    }
}
