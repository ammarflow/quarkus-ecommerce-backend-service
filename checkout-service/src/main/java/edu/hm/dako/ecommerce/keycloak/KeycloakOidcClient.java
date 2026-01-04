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
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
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
     * Fallback lifetime (in seconds) used when the token expiration cannot be extracted.
     */
    private static final long EXP_FALLBACK_SECONDS = 60;

    /**
     * Minimum number of dot-separated JWT parts expected (header.payload[.signature]).
     */
    private static final int JWT_MIN_PARTS = 2;

    /**
     * Index of the payload part in a dot-separated JWT string.
     */
    private static final int JWT_PAYLOAD_PART_INDEX = 1;

    /**
     * Ensures only one thread refreshes the token at a time.
     */
    private final ReentrantLock refreshLock = new ReentrantLock();

    /**
     * JSON mapper used to parse JWT payload data.
     */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Cached access token to avoid unnecessary refreshes.
     */
    private final AtomicReference<String> cachedAccessToken = new AtomicReference<>();

    /**
     * Cached token expiration time as epoch seconds.
     */
    private final AtomicLong cachedTokenExpEpochSeconds = new AtomicLong(0L);

    @ConfigProperty(name = "quarkus.oidc.auth-server-url")
    private String keycloakServerUrl;
    @ConfigProperty(name = "quarkus.oidc.client-id")
    private String keycloakClientId;
    @ConfigProperty(name = "quarkus.oidc.credentials.secret")
    private String keycloakClientSecret;
    @Inject
    private OidcClients oidcClients;

    /**
     * Returns a service access token (client_credentials).
     *
     * <p>
     * If a cached token is still valid, it is returned, otherwise a new token is fetched from
     * Keycloak and cached.
     * </p>
     *
     * @return the raw access token (JWT) without "Bearer "
     * @throws IOException if Keycloak did not return an access token
     *
     */
    public String getClientToken() throws IOException {
        if (isTokenStillValid()) {
            return cachedAccessToken.get();
        }
        refreshLock.lock();
        try {
            if (isTokenStillValid()) {
                return cachedAccessToken.get();
            }

            final String freshToken = fetchNewTokenFromKeycloak();

            if (freshToken == null || freshToken.isBlank()) {
                throw new IOException("Keycloak did not return an access token");
            }
            long exp = extractExpEpochSeconds(freshToken);

            cachedAccessToken.set(freshToken);
            cachedTokenExpEpochSeconds.set(exp);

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
        final String token = cachedAccessToken.get();
        if (token == null) {
            return false;
        }
        final long now = Instant.now().getEpochSecond();
        final long exp = cachedTokenExpEpochSeconds.get();
        return (exp - REFRESH_BUFFER_SECONDS) > now;
    }

    /**
     * Fetches a new access token from Keycloak using client_credentials.
     *
     * @return a fresh raw access token (JWT) without "Bearer "
     * @throws IOException if the OIDC call fails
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

            final TokensHelper tokenHelper = new TokensHelper();
            Tokens tokens = tokenHelper.getTokens(client)
                    .subscribeAsCompletionStage()
                    .toCompletableFuture().join();

            return tokens.getAccessToken();
        } catch (CompletionException | CancellationException e) {
            throw new IOException("Keycloak OIDC client call failed", e);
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
     */
    private long extractExpEpochSeconds(final String jwt) {
        final long now = Instant.now().getEpochSecond();

        if (jwt == null || jwt.isBlank()) {
            return now + EXP_FALLBACK_SECONDS;
        }

        final String[] parts = jwt.split("\\.");
        if (parts.length < JWT_MIN_PARTS) {
            return now + EXP_FALLBACK_SECONDS;
        }

        try {
            byte[] decoded = Base64.getUrlDecoder().decode(parts[JWT_PAYLOAD_PART_INDEX]);
            JsonNode payload = objectMapper.readTree(decoded);

            JsonNode expNode = payload.get("exp");
            if (expNode != null && expNode.isNumber()) {
                return expNode.asLong();
            }

            return now + EXP_FALLBACK_SECONDS;

        } catch (IllegalArgumentException | IOException e) {
            LOGGER.warning("Could not parse JWT exp claim, using fallback expiry: " + e.getMessage());
            return now + EXP_FALLBACK_SECONDS;
        }
    }
}