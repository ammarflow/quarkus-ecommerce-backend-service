package security;

import io.quarkus.security.identity.SecurityIdentity;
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
    private SecurityIdentity securityIdentity;

    @Inject
    private JsonWebToken jwt;

    /**
     * Validates the presence and format of the Bearer token and checks if the session is valid.
     *
     * @param authorizationHeaderValue The raw Authorization header string from the request.
     * @throws WebApplicationException with 401 status if validation fails.
     */
    public void validateToken(final String authorizationHeaderValue) {
        if (authorizationHeaderValue == null || !authorizationHeaderValue.startsWith("Bearer ")) {
            throwProblem(Response.Status.UNAUTHORIZED, "No valid Bearer token provided.");
        }

        if (securityIdentity == null || securityIdentity.isAnonymous()) {
            throwProblem(Response.Status.UNAUTHORIZED, "Token invalid or expired.");
        }
    }

    /**
     * Ensures that the authenticated user possesses a specific role.
     * Throws a Forbidden exception if the role is missing.
     *
     * @param requiredRole The role name required to access the resource (e.g., "user", "webshopadmin").
     * @throws WebApplicationException with 403 status if the role is missing.
     */
    public void ensureUserHasRole(final String requiredRole) {
        if (!securityIdentity.hasRole(requiredRole)) {
            String userName = (securityIdentity.getPrincipal() != null)
                    ? securityIdentity.getPrincipal().getName() : "Unknown";

            LOGGER.warning("User " + userName + " missing role: " + requiredRole);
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
        return securityIdentity.hasRole(role);
    }

    /**
     * Extracts the User ID (Subject/sub) from the JSON Web Token.
     *
     * @return The User ID as a string.
     * @throws WebApplicationException with 401 status if the subject is missing.
     */
    public String getUserIdFromToken() {
        String userId = (jwt != null) ? jwt.getSubject() : null;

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
