package edu.hm.dako.ecommerce;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.logging.Logger;

/**
 * Validates security tokens and checks user roles against the JWT.
 */
@ApplicationScoped
public class SecurityValidator {
    private static final Logger LOGGER = Logger.getLogger(SecurityValidator.class.getName());

    @Inject
    private JsonWebToken jwt;

    /**
     * Validates the presence and format of the Bearer token.
     *
     * @param authorizationHeaderValue The raw Authorization header string.
     */
    public void validateToken(final String authorizationHeaderValue) {
        if (authorizationHeaderValue == null || !authorizationHeaderValue.startsWith("Bearer ")) {
            throwProblem(Response.Status.UNAUTHORIZED, "No valid Bearer token provided.");
        }

        if (jwt == null || jwt.getName() == null) {
            throwProblem(Response.Status.UNAUTHORIZED, "Token invalid or expired.");
        }
    }

    /**
     * Ensures that the authenticated user possesses a specific role.
     * Throws a Forbidden exception if the role is missing.
     *
     * @param requiredRole The role required to access the resource.
     */
    public void ensureUserHasRole(final String requiredRole) {
        if (!jwt.getGroups().contains(requiredRole)) {
            LOGGER.warning("User " + jwt.getName() + " missing role: " + requiredRole);
            throwProblem(Response.Status.FORBIDDEN, "User missing required role: " + requiredRole);
        }
    }

    /**
     * Checks if the user has a specific role without throwing an exception.
     * Useful for conditional logic (e.g., allow if Admin OR Customer).
     *
     * @param role The role to check for.
     * @return true if the user has the role, false otherwise.
     */
    public boolean hasRole(final String role) {
        return jwt.getGroups().contains(role);
    }

    /**
     * Extracts the User ID (Subject) from the JWT.
     *
     * @return The User ID string.
     */
    public String getUserIdFromToken() {
        String userId = jwt.getSubject();

        if (userId == null) {
            throwProblem(Response.Status.UNAUTHORIZED, "Token contains no User ID (sub).");
        }
        return userId;
    }

    /**
     * Helper method to throw a WebApplicationException with a specific status and detail message.
     *
     * @param status The HTTP status code.
     * @param detail The error detail message.
     */
    private void throwProblem(final Response.Status status, final String detail) {
        throw new WebApplicationException(detail, status);
    }
}
