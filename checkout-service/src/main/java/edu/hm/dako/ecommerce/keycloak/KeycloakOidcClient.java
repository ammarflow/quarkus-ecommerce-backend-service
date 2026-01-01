package edu.hm.dako.ecommerce.keycloak;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.oidc.client.OidcClient;
import io.quarkus.oidc.client.OidcClientConfig;
import io.quarkus.oidc.client.OidcClients;
import io.quarkus.oidc.client.Tokens;
import io.quarkus.oidc.client.runtime.TokensHelper;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Logger;

/**
 * Retrieves a Keycloak access token using the client_credentials grant and caches it in memory.
 *
 * <p>
 * The cached token is reused until shortly before it expires to avoid requesting a new token
 * on every downstream call (important under parallel load).
 * </p>
 */
@ApplicationScoped
public class KeycloakOidcClient {

    private static final Logger LOGGER = Logger.getLogger(KeycloakOidcClient.class.getName());

    /**
     * Refresh the token this many seconds before it expires (safety buffer).
     */
    private static final long REFRESH_BUFFER_SECONDS = 30;
    /**
     * Ensures only one thread refreshes the token at a time.
     */
    private final ReentrantLock refreshLock = new ReentrantLock();
    private final ObjectMapper objectMapper = new ObjectMapper();
    @ConfigProperty(name = "quarkus.oidc.auth-server-url")
    private String keycloakServerUrl;
    @ConfigProperty(name = "quarkus.oidc.client-id")
    private String keycloakClientId;
    @ConfigProperty(name = "quarkus.oidc.credentials.secret")
    private String keycloakClientSecret;
    @Inject
    private OidcClients oidcClients;
    /**
     * Cached raw access token (JWT) without the "Bearer " prefix.
     */
    private volatile String cachedAccessToken;

    /**
     * Expiry timestamp (epoch seconds) of the cached token (from JWT claim "exp").
     */
    private volatile long cachedTokenExpEpochSeconds;

    /**
     * Returns a service access token (client_credentials).
     *
     * <p>
     * If a cached token is still valid, it is returned, otherwise a new token is fetched from
     * Keycloak and cached.
     * </p>
     *
     * @return the raw access token (JWT) without "Bearer "
     * @throws IOException if the JWT payload cannot be parsed to read the expiry time
     */
    public String getClientToken() throws IOException {
        if (isTokenStillValid()) {
            return cachedAccessToken;
        }
        refreshLock.lock();
        try {
            if (isTokenStillValid()) {
                return cachedAccessToken;
            }

            String freshToken = fetchNewTokenFromKeycloak();
            long exp = extractExpEpochSeconds(freshToken);

            cachedAccessToken = freshToken;
            cachedTokenExpEpochSeconds = exp;

            LOGGER.info("Fetched NEW service token (clientId=" + keycloakClientId + ", exp=" + exp + ")");
            return freshToken;

        } finally {
            refreshLock.unlock();
        }
    }

    /**
     * Checks whether the cached token is still valid (including a safety buffer).
     *
     * @return {@code true} if the cached token exists and is not close to expiry, otherwise {@code false}
     */
    private boolean isTokenStillValid() {
        if (cachedAccessToken == null) {
            return false;
        }
        long now = Instant.now().getEpochSecond();
        return (cachedTokenExpEpochSeconds - REFRESH_BUFFER_SECONDS) > now;
    }

    /**
     * Fetches a new access token from Keycloak using client_credentials.
     *
     * @return a fresh raw access token (JWT) without "Bearer "
     */
    private String fetchNewTokenFromKeycloak() throws IOException {
        OidcClientConfig cfg = new OidcClientConfig();
        cfg.setId("checkout-oidc-client");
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

            return tokens.getAccessToken();
        }
    }

    /**
     * Extracts the "exp" (expiry) claim from the JWT payload.
     *
     * <p>
     * JWT format: {@code header.payload.signature}. The payload is Base64URL-decoded and parsed as JSON.
     * </p>
     *
     * @param jwt the raw JWT access token
     * @return the expiry time as epoch seconds; falls back to "now + 60s" if no exp is present
     * @throws IOException if the payload cannot be parsed as JSON
     */
    private long extractExpEpochSeconds(String jwt) throws IOException {
        String[] parts = jwt.split("\\.");
        if (parts.length < 2) {
            return Instant.now().getEpochSecond() + 60;
        }

        String payloadJson = new String(
                Base64.getUrlDecoder().decode(parts[1]),
                StandardCharsets.UTF_8
        );

        JsonNode payload = objectMapper.readTree(payloadJson);
        JsonNode expNode = payload.get("exp");

        if (expNode == null || !expNode.isNumber()) {
            return Instant.now().getEpochSecond() + 60;
        }

        return expNode.asLong();
    }
}