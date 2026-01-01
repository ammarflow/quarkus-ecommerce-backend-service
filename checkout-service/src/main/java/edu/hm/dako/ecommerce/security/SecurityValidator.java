package edu.hm.dako.ecommerce.security;

import edu.hm.dako.ApiException;
import edu.hm.dako.model.Problem;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Central helper for validating JWT-based security and building Problem responses.
 */
@ApplicationScoped
public class SecurityValidator {

    private static final Logger LOGGER = Logger.getLogger(SecurityValidator.class.getName());
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String ROLE_ORDER_SERVICE = "order-service";

    private static final int HTTP_UNAUTHORIZED = 401;
    private static final int HTTP_SERVER_ERROR_MIN = 500;
    private static final int UPSTREAM_NO_RESPONSE = 0;

    @ConfigProperty(name = "checkout.checkout-service.base-url")
    private String checkoutServiceBaseUrl;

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
     * Checks if the current user has the order-service role.
     *
     * @return true if the user has the required role
     */
    public boolean verifyOrderServiceRole() {
        boolean allowed = verifyThatUserIsLoggedIn() && identity.hasRole(ROLE_ORDER_SERVICE);
        if (!allowed) {
            LOGGER.warning("verifyOrderServiceRole: user is not in role '" + ROLE_ORDER_SERVICE + "'");
        }
        return allowed;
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
        problem.setInstance(checkoutServiceBaseUrl);

        throw new WebApplicationException(detail,
                Response.status(status)
                        .entity(problem)
                        .type("application/problem+json")
                        .build());
    }

    /**
     * Maps upstream HTTP status codes to checkout-service status codes.
     *
     * @param e upstream ApiException
     * @return mapped Response.Status for checkout service
     */
    public Response.Status mapUpstreamToCheckoutStatus(final ApiException e) {
        if (e == null) {
            return Response.Status.SERVICE_UNAVAILABLE;
        }
        if (e.getCode() == HTTP_UNAUTHORIZED) {
            return Response.Status.UNAUTHORIZED;
        }
        if (e.getCode() >= HTTP_SERVER_ERROR_MIN || e.getCode() == UPSTREAM_NO_RESPONSE) {
            return Response.Status.SERVICE_UNAVAILABLE;
        }
        return Response.Status.CONFLICT;
    }

    /**
     * Logs detailed information about an upstream service error.
     *
     * @param operation logical operation name (e.g. ProductService.reserveProducts)
     * @param e         upstream ApiException
     */
    public void logUpstreamError(final String operation, final ApiException e) {
        LOGGER.log(Level.SEVERE,
                operation + " failed: code=" + e.getCode() + ", body=" + safeBody(e),
                e);
    }

    /**
     * Returns a safe string representation of the upstream response body.
     *
     * @param e upstream ApiException
     * @return response body or message as fallback
     */
    public String safeBody(final ApiException e) {
        if (e == null) {
            return null;
        }
        if (e.getResponseBody() != null) {
            return e.getResponseBody();
        }
        return e.getMessage();
    }
}