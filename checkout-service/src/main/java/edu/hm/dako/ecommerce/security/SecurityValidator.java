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
        requireAuthorizationHeader(authorizationHeaderValue);
        requireBearerPrefix(authorizationHeaderValue);

        final String token = extractBearerToken(authorizationHeaderValue);
        requireNonEmptyToken(token);

        requireLoggedIn();
    }

    /**
     * Requires a non-blank Authorization header.
     *
     * @param authorizationHeaderValue raw Authorization header value
     * @throws WebApplicationException if missing or blank
     */
    private void requireAuthorizationHeader(final String authorizationHeaderValue) {
        if (authorizationHeaderValue == null || authorizationHeaderValue.isBlank()) {
            LOGGER.warning("validateToken: Missing or blank Authorization header");
            throw problem(Response.Status.UNAUTHORIZED, "Unauthorized", "Missing Authorization header");
        }
    }

    /**
     * Requires the Authorization header to start with the Bearer prefix.
     *
     * @param authorizationHeaderValue raw Authorization header value
     * @throws WebApplicationException if prefix is missing
     */
    private void requireBearerPrefix(final String authorizationHeaderValue) {
        if (!authorizationHeaderValue.startsWith(BEARER_PREFIX)) {
            LOGGER.warning("validateToken: Authorization header does not start with 'Bearer '");
            throw problem(Response.Status.UNAUTHORIZED, "Unauthorized",
                    "Authorization header must start with 'Bearer '");
        }
    }

    /**
     * Extracts the JWT part from the Authorization header (without 'Bearer').
     *
     * @param authorizationHeaderValue raw Authorization header value
     * @return trimmed token string (maybe empty)
     */
    private String extractBearerToken(final String authorizationHeaderValue) {
        return authorizationHeaderValue.substring(BEARER_PREFIX.length()).trim();
    }

    /**
     * Requires a non-empty Bearer token value.
     *
     * @param token extracted token (without prefix)
     * @throws WebApplicationException if empty
     */
    private void requireNonEmptyToken(final String token) {
        if (token.isEmpty()) {
            LOGGER.warning("validateToken: Bearer token is empty");
            throw problem(Response.Status.UNAUTHORIZED, "Unauthorized", "Bearer token is empty");
        }
    }

    /**
     * Requires an authenticated principal to be present.
     *
     * @throws WebApplicationException if unauthenticated
     */
    private void requireLoggedIn() {
        if (verifyThatUserIsLoggedIn()) {
            return;
        }
        LOGGER.warning("No authenticated principal found");
        throw problem(Response.Status.UNAUTHORIZED, "Unauthorized", "Invalid or expired token");
    }

    /**
     * Checks if a user is authenticated based on SecurityIdentity.
     *
     * @return true if a logged-in user exists
     */
    public boolean verifyThatUserIsLoggedIn() {
        return identity != null
                && !identity.isAnonymous()
                && identity.getPrincipal() != null
                && identity.getPrincipal().getName() != null;
    }

    /**
     * Ensures the current identity has the order-service role.
     *
     * @throws WebApplicationException if the role is missing
     */
    public void requireOrderServiceRole() {
        requireLoggedIn();

        if (!identity.hasRole(ROLE_ORDER_SERVICE)) {
            LOGGER.warning("requireOrderServiceRole: user is not in role '" + ROLE_ORDER_SERVICE + "'");
            throw problem(Response.Status.FORBIDDEN, "Forbidden",
                    "Only the Order Service is allowed to access this basket");
        }
    }

    /**
     * Extracts the user ID from the JWT subject.
     *
     * @return authenticated user UUID
     */
    public UUID getUserId() {
        final String subject = jwt != null ? jwt.getSubject() : null;

        if (subject == null || subject.isBlank()) {
            throw problem(Response.Status.UNAUTHORIZED,
                    "Invalid Token",
                    "Token subject is missing");
        }

        try {
            return UUID.fromString(subject);
        } catch (IllegalArgumentException e) {
            throw problem(Response.Status.UNAUTHORIZED,
                    "Invalid Token",
                    "Token subject is not a valid UUID", e);
        }
    }

    /**
     * Creates a {@link WebApplicationException} with an RFC7807 Problem body.
     *
     * @param status HTTP status to return
     * @param title  short problem title
     * @param detail human-readable problem details
     * @return exception that carries the Problem response
     */
    public WebApplicationException problem(final Response.Status status,
                                           final String title,
                                           final String detail) {
        return problem(status, title, detail, null);
    }

    /**
     * Creates a {@link WebApplicationException} with an RFC7807 Problem body and an optional cause.
     *
     * <p>Use the {@code cause} variant only when rethrowing from a {@code catch} block.</p>
     *
     * @param status HTTP status to return
     * @param title  short problem title
     * @param detail human-readable problem details
     * @param cause  underlying cause (perhaps {@code null})
     * @return exception that carries the Problem response
     */
    public WebApplicationException problem(final Response.Status status,
                                           final String title,
                                           final String detail,
                                           final Throwable cause) {

        final Problem p = new Problem();
        p.setStatus(status.getStatusCode());
        p.setTitle(title);
        p.setDetail(detail);
        p.setInstance(checkoutServiceBaseUrl);

        final Response r = Response.status(status)
                .entity(p)
                .type("application/problem+json")
                .build();

        if (cause == null) {
            return new WebApplicationException(detail, r);
        }
        return new WebApplicationException(detail, cause, r);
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