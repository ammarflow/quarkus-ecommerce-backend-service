package edu.hm.dako.ecommerce;

import edu.hm.dako.model.Problem;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Provides technical utility methods for the Product Service, such as ID parsing and standardized error generation.
 */
@ApplicationScoped
public class ProductServiceUtils {

    private static final Logger LOGGER = Logger.getLogger(ProductServiceUtils.class.getName());

    /**
     * Aborts the current request immediately by throwing a standardized WebApplicationException containing a Problem JSON.
     *
     * @param status The HTTP status code to return (e.g., 400, 404).
     * @param title  A short summary of the error.
     * @param detail A detailed explanation of what went wrong.
     * @throws WebApplicationException always thrown to stop execution.
     */
    public void throwProblem(final Response.Status status, final String title, final String detail) {
        Problem problem = new Problem();
        problem.setStatus(status.getStatusCode());
        problem.setTitle(title);
        problem.setDetail(detail);
        problem.setInstance("http://localhost:8082/");
        throw new WebApplicationException(detail, Response.status(status).entity(problem).build());
    }

    /**
     * Safely attempts to parse an object into a UUID.
     * Throws a HTTP 400 Bad Request error if the input is null or not a valid UUID string.
     *
     * @param rawId The raw object (usually a String) to parse.
     * @return The parsed UUID.
     */
    public UUID parseProductId(final Object rawId) {
        if (rawId == null) {
            throw new IllegalArgumentException("Product ID is null");
        }
        try {
            return UUID.fromString(rawId.toString());
        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.FINE, "Invalid UUID format provided", e);
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Format", "Product ID is not a valid UUID");
            return null; // Unreachable, but required by compiler
        }
    }
}