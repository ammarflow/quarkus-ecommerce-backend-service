package edu.hm.dako.ecommerce;

import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response;

/**
 * Acts as the centralized security gatekeeper for the application.
 * It handles the validation of incoming authentication tokens and enforces role-based access control policies.
 */
@ApplicationScoped
public class SecurityValidator {

    private static final String BEARER_PREFIX = "Bearer ";

    @Inject
    private SecurityIdentity securityIdentity;

    @Inject
    private ProductServiceUtils utils;

    /**
     * Validates the structural integrity and presence of the Authorization header.
     * Ensures that a valid Bearer token is provided and that the underlying security identity has been established.
     *
     * @param authorizationHeaderValue The raw 'Authorization' header string from the HTTP request.
     */
    public void validateToken(final String authorizationHeaderValue) {
        if (authorizationHeaderValue == null || authorizationHeaderValue.isBlank()) {
            utils.throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Missing Authorization header");
        }
        if (!authorizationHeaderValue.startsWith(BEARER_PREFIX)) {
            utils.throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Authorization header must start with 'Bearer '");
        }

        String token = authorizationHeaderValue.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            utils.throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Bearer token is empty");
        }

        if (securityIdentity == null || securityIdentity.isAnonymous()) {
            utils.throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Invalid or expired token");
        }
    }

    /**
     * Enforces strict role-based access control (RBAC).
     * Stops the request execution with a 403 Forbidden error if the authenticated user lacks the required permission.
     *
     * @param roleName The specific role required to access the protected resource (e.g., 'webshopadmin').
     */
    public void ensureUserHasRole(final String roleName) {
        if (!userHasRole(roleName)) {
            utils.throwProblem(Response.Status.FORBIDDEN, "Forbidden", "Access Denied. Required role: " + roleName);
        }
    }

    /**
     * Checks if the user has a specific role without throwing an exception.
     *
     * @param roleName The specific role required to access the protected resource (e.g., 'webshopadmin').
     * @return true if the user has the role, false otherwise.
     */
    public boolean userHasRole(final String roleName) {
        return securityIdentity != null && !securityIdentity.isAnonymous() && securityIdentity.hasRole(roleName);
    }
}