package edu.hm.dako.ecommerce.security;

import edu.hm.dako.model.Problem;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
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
    private static final String INSTANCE_URI = "http://localhost:8084/orders";

    @Inject
    SecurityIdentity securityIdentity;

    @Inject
    private JsonWebToken jwt;

    /**
     * Validates that a user is logged in (Identity exists and is not anonymous).
     * @throws WebApplicationException with 401 status if validation fails.
     */
    public void verifyUserIsLoggedIn() {
        if (securityIdentity == null || securityIdentity.isAnonymous() || securityIdentity.getPrincipal() == null) {
            LOGGER.warning("Access denied: User is anonymous or identity is missing.");
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "You must be logged in.");
        }
    }

    /**
     * Extracts the User ID (Subject/sub) from the JWT token.
     * @return The User UUID.
     * @throws WebApplicationException with 401 if token is invalid.
     */
    public UUID getUserId() {
        try {
            String subject = jwt.getSubject();
            if (subject == null || subject.isBlank()) {
                throwProblem(Response.Status.UNAUTHORIZED, "Invalid Token", "Token subject is missing");
            }
            return UUID.fromString(subject);
        } catch (IllegalArgumentException e) {
            throwProblem(Response.Status.UNAUTHORIZED, "Invalid Token", "Token subject is not a valid UUID");
            return null; // unreachable
        }
    }

    /**
     * Creates a standardized Problem response and throws it as WebApplicationException.
     * Replaces ErrorFactory.createAndThrow.
     *
     * @param status HTTP status code
     * @param title  Short error summary
     * @param detail Detailed error message
     */
    public void throwProblem(final Response.Status status, final String title, final String detail) {
        Problem problem = new Problem();
        problem.setStatus(status.getStatusCode());
        problem.setTitle(title);
        problem.setDetail(detail);
        problem.setInstance(INSTANCE_URI);

        throw new WebApplicationException(detail,
                Response.status(status)
                        .entity(problem)
                        .type("application/problem+json")
                        .build());
    }
}