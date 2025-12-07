package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.core.JsonProcessingException;
import edu.hm.dako.CheckoutServiceApi;
import edu.hm.dako.model.Basket;
import edu.hm.dako.model.BasketEvent;
import edu.hm.dako.model.Problem;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;


/**
 * This class implements the REST endpoints described in the
 * src/main/resources/checkout-openapi.yaml Open API specification.
 */
@ApplicationScoped
public class CheckoutService implements CheckoutServiceApi {

    private static final Logger LOGGER = Logger.getLogger(CheckoutService.class.getName());

    private static final String BEARER_PREFIX = "Bearer ";

    @Inject
    private JsonWebToken jwt;

    @Inject
    private SecurityIdentity identity;

    @Inject
    private KafkaService kafkaService;

    @Inject
    private DBService dbService;

    @Inject
    private BasketMapper basketMapper;

    @Override
    @Transactional
    public Basket initializeBasket(final Basket basket, final String authorizationHeaderValue) {

        // 1. Token validieren
        validateToken(authorizationHeaderValue);

        // 2. User setzen
        UUID userId = getUserId();

        // 3. Entity bauen
        BasketEntity entity = basketMapper.toEntity(basket, userId);

        // 4. Persistieren
        dbService.createBasket(entity);

        // 5. API-Response aus persistierter Entity erzeugen
        Basket basketResult = basketMapper.toDto(entity);

        // 6.Event senden
        sendMessage(basketResult);

        return basketResult;

    }

    /**
     * Retrieves a basket by its ID for the Order Service.
     *
     * <p>
     * This method validates the caller's authentication and ensures that only
     * the Order Service is authorized to access the basket. If the basket exists,
     * the stored BasketEntity is converted into the corresponding API model
     * (Basket, BasketItem, Product) before being returned.
     * </p>
     *
     * @param basketId                 the UUID of the basket to retrieve
     * @param authorizationHeaderValue the raw Authorization header containing the bearer token
     * @return a Basket model containing all items and product snapshots if found
     * @throws WebApplicationException if authentication fails (401), caller is not the order service (403),
     *                                 or no basket exists for the provided ID (404)
     */
    @Transactional(Transactional.TxType.SUPPORTS)
    @Override
    public Basket getBasket(final UUID basketId, final String authorizationHeaderValue) {

        // 1. Token vorhanden + korrektes Format?
        validateToken(authorizationHeaderValue);

        // 2. Sicherstellen, dass nur der Order-Service diesen Endpoint aufrufen darf
        if (!verifyThatUserIsInRole("orderservice")) {
            throwProblem(Response.Status.FORBIDDEN, "Forbidden", "Order Service not allowed to access baskets");
        }

        // 3. Basket aus der DB holen
        BasketEntity entity = dbService.getBasket(basketId);
        if (entity == null) {
            throwProblem(Response.Status.NOT_FOUND, "Not Found", "Basket not found for ID: " + basketId);
        }
        return basketMapper.toDto(entity);
    }

    /**
     * Validates the Authorization header before Quarkus processes the JWT.
     * Ensures that a token is present and correctly formatted (Bearer <token>).
     * Does NOT validate the token cryptographically – that is handled by Quarkus.
     *
     * @param authorizationHeaderValue the bearer token
     */
    private void validateToken(final String authorizationHeaderValue) {

        if (isMissingOrBlank(authorizationHeaderValue)) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Missing Authorization header");
        }

        if (!hasValidBearerPrefix(authorizationHeaderValue)) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Authorization header must start with 'Bearer '");
        }

        String token = authorizationHeaderValue.substring(BEARER_PREFIX.length()).trim();

        if (token.isEmpty()) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Bearer token is empty");
        }

        if (!verifyThatUserIsLoggedIn()) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Invalid or expired token");
        }
    }

    /**
     * Checks whether the Authorization header is missing or blank.
     *
     * @param authorizationHeaderValue the raw Authorization header value
     * @return true if the header is null or empty, false otherwise
     */
    private boolean isMissingOrBlank(final String authorizationHeaderValue) {
        return authorizationHeaderValue == null || authorizationHeaderValue.isBlank();
    }

    /**
     * Checks whether the Authorization header starts with the required "Bearer " prefix.
     * Assumes the header is non-null (must be checked beforehand).
     *
     * @param authorizationHeaderValue the raw Authorization header value
     * @return true if the header begins with 'Bearer', false otherwise
     */
    private boolean hasValidBearerPrefix(final String authorizationHeaderValue) {
        return authorizationHeaderValue.startsWith("Bearer ");
    }

    /**
     * Throws a WebApplicationException containing a Problem JSON.
     * Centralizes error handling so all endpoints return consistent
     * HTTP status codes and problem details.
     *
     * @param status the HTTP status to return
     * @param title  short summary of the problem
     * @param detail detailed explanation for the client
     * @throws WebApplicationException always thrown with the Problem JSON
     */
    private void throwProblem(Response.Status status, String title, String detail) {
        Problem problem = new Problem();
        problem.setStatus(status.getStatusCode());
        problem.setTitle(title);
        problem.setDetail(detail);
        problem.setInstance("http://localhost:8083/");

        throw new WebApplicationException(detail, Response.status(status).entity(problem).build());
    }

    /**
     * Checks whether a valid and non-anonymous user identity is available.
     * This method is used for authentication checks after Quarkus has processed the JWT.
     * A user is considered logged in if:
     * - a SecurityIdentity instance exists,
     * - the identity is not anonymous,
     * - and the principal name (subject of the token) is present.
     *
     * @return true if a valid, authenticated user is available; false otherwise.
     * @throws WebApplicationException can be thrown by callers if authentication fails.
     */
    private boolean verifyThatUserIsLoggedIn() {
        return identity != null && !identity.isAnonymous() && identity.getPrincipal().getName() != null;
    }

    /**
     * Checks whether the current authenticated user has the required role.
     * This method should be used for authorization logic (HTTP 403 cases).
     * The method first verifies that the user is logged in and then checks
     * whether the SecurityIdentity contains the specified role.
     *
     * @param roleName the required role name (e.g. "orderservice", "admin").
     * @return true if the authenticated user has the specified role; false otherwise.
     */
    private boolean verifyThatUserIsInRole(final String roleName) {
        return verifyThatUserIsLoggedIn() && identity.hasRole(roleName);
    }

    /**
     * Extracts the authenticated user's UUID from the JWT.
     * The method expects that the JWT subject contains a valid UUID.
     *
     * @return the user ID as a UUID
     * @throws IllegalArgumentException if the subject is not a valid UUID
     */
    private UUID getUserId() {
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException e) {
            throwProblem(Response.Status.UNAUTHORIZED, "Invalid Token", "Token subject is not a valid UUID");
            return null;
        }
    }

    /**
     * Publishes a BasketEvent to Kafka to notify the Order Service
     * that a new basket has been successfully created.
     * The event only contains the basketId; the Order Service will
     * use this ID to fetch the full basket via the GET endpoint.
     *
     * @param basket the newly created basket
     */
    private void sendMessage(final Basket basket) {
        try {
            BasketEvent event = new BasketEvent();
            event.setBasketId(basket.getBasketId());
            event.setEventType("BASKET_CREATED");
            kafkaService.publishEvent(event);
            LOGGER.info("BasketEvent successfully published for basketId=" + basket.getBasketId());
        } catch (JsonProcessingException e) {
            LOGGER.log(Level.SEVERE, "Could not publish basket event " + e.getMessage(), e);
        }
    }
}