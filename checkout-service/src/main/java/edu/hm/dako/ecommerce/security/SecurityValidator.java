package edu.hm.dako.ecommerce.security;

import edu.hm.dako.model.Problem;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.UUID;

/**
 * Central security validator for the checkout service.
 * Validates Authorization headers, authenticated users and required roles.
 */
@ApplicationScoped
public class SecurityValidator {

    private static final String BEARER_PREFIX = "Bearer ";

    @Inject
    SecurityIdentity securityIdentity;

    @Inject
    JsonWebToken jwt;

    /**
     * Validates the Authorization header and the authenticated user.
     *
     * @param authorizationHeaderValue raw Authorization header value
     */
    public void validateToken(final String authorizationHeaderValue) {
        if (authorizationHeaderValue == null || authorizationHeaderValue.isBlank()) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Missing Authorization header");
        }

        if (!authorizationHeaderValue.startsWith(BEARER_PREFIX)) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized",
                    "Authorization header must start with 'Bearer '");
        }

        final String token = authorizationHeaderValue.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Bearer token is empty");
        }

        if (securityIdentity == null || securityIdentity.isAnonymous()
                || securityIdentity.getPrincipal() == null
                || securityIdentity.getPrincipal().getName() == null) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Invalid or expired token");
        }
    }

    /**
     * Ensures that the authenticated user has the given role.
     *
     * @param roleName required role (e.g. "orderservice")
     */
    public void ensureUserHasRole(final String roleName) {
        if (securityIdentity == null
                || securityIdentity.isAnonymous()
                || !securityIdentity.hasRole(roleName)) {
            throwProblem(Response.Status.FORBIDDEN, "Forbidden",
                    "Authenticated user does not have required role: " + roleName);
        }
    }

    /**
     * Extracts the user id from the JWT subject and converts it to a UUID.
     *
     * @return user id as UUID
     */
    public UUID getUserId() {
        final String subject = jwt.getSubject();
        if (subject == null) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized",
                    "Token subject is missing");
        }

        try {
            return UUID.fromString(subject);
        } catch (IllegalArgumentException ex) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized",
                    "Token subject is not a valid UUID");
            return null; // wird in der Praxis nie erreicht
        }
    }

    private void throwProblem(final Response.Status status, final String title, final String detail) {
        final Problem problem = new Problem();
        problem.setStatus(status.getStatusCode());
        problem.setTitle(title);
        problem.setDetail(detail);
        problem.setInstance("/checkout-service");

        throw new WebApplicationException(
                detail,
                Response.status(status).entity(problem).build()
        );
    }
}