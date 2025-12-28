package edu.hm.dako.ecommerce.security;

import edu.hm.dako.model.Problem;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.UUID;
import java.util.logging.Logger;

/**
 * Central helper for validating JWT-based security and building Problem responses.
 * Replaces ErrorFactory and centralizes security checks.
 */
@ApplicationScoped
public class SecurityValidator {

    private static final Logger LOGGER = Logger.getLogger(SecurityValidator.class.getName());
    private static final String BEARER_PREFIX = "Bearer ";

    @ConfigProperty(name = "order.order-service.base-url")
    private String orderServiceBaseURL;

    @Inject
    private SecurityIdentity identity;

    @Inject
    private JsonWebToken jwt;

    /**
     * Validates the Authorization header and authenticated identity.
     *
     * @param authorizationHeaderValue Authorization header
     */
    public void validateToken(final String authorizationHeaderValue) {

        if (authorizationHeaderValue == null || authorizationHeaderValue.isBlank()) {
            LOGGER.warning("validateToken: Missing or blank Authorization header");
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Missing Authorization header");
            return;
        }

        if (!authorizationHeaderValue.startsWith(BEARER_PREFIX)) {
            LOGGER.warning("validateToken: Authorization header does not start with 'Bearer '");
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized",
                    "Authorization header must start with 'Bearer '");
            return;
        }

        String token = authorizationHeaderValue.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            LOGGER.warning("validateToken: Bearer token is empty");
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Bearer token is empty");
            return;
        }

        if (!verifyThatUserIsLoggedIn()) {
            LOGGER.warning("validateToken: SecurityIdentity is anonymous or principal is missing");
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Invalid or expired token");
        }
    }

    /**
     * Extracts the user ID from the JWT subject.
     *
     * @return authenticated user UUID
     */
    public UUID getUserId() {
        try {
            String subject = jwt.getSubject();
            if (subject == null || subject.isBlank()) {
                LOGGER.warning("getUserId: JWT subject is null or blank");
                throwProblem(Response.Status.UNAUTHORIZED, "Invalid Token", "Token subject is missing");
                return null;
            }
            return UUID.fromString(subject);
        } catch (IllegalArgumentException e) {
            LOGGER.warning("getUserId: JWT subject is not a valid UUID: " + e.getMessage());
            throwProblem(Response.Status.UNAUTHORIZED, "Invalid Token", "Token subject is not a valid UUID");
            return null;
        }
    }

    /**
     * Checks if a user is authenticated based on SecurityIdentity.
     *
     * @return true if a logged-in user exists
     */
    public boolean verifyThatUserIsLoggedIn() {
        boolean loggedIn = identity != null
                && !identity.isAnonymous()
                && identity.getPrincipal() != null
                && identity.getPrincipal().getName() != null;

        if (!loggedIn) {
            LOGGER.warning("verifyThatUserIsLoggedIn: no authenticated principal found");
        }
        return loggedIn;
    }

    /**
     * Creates a Problem response and throws it as WebApplicationException.
     *
     * @param status http status
     * @param title  title of problem
     * @param detail detail message
     */
    public void throwProblem(final Response.Status status,
                             final String title,
                             final String detail) {

        Problem problem = new Problem();
        problem.setStatus(status.getStatusCode());
        problem.setTitle(title);
        problem.setDetail(detail);
        problem.setInstance(orderServiceBaseURL);

        throw new WebApplicationException(detail,
                Response.status(status)
                        .entity(problem)
                        .type("application/problem+json")
                        .build());
    }
}