package edu.hm.dako.ecommerce;

import edu.hm.dako.model.Problem;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

/**
 * Utility class for generating standardized error responses.
 */
public class ErrorFactory {

    /**
     * Erstellt eine Exception gemäß E-Mail-Vorgabe.
     * @param status The HTTP status code (e.g. 404 Not Found).
     * @param detail A detailed description of the error.
     * @param title A short summary of the error.
     */
    public static void createAndThrow(final Response.Status status,
                                      final String detail, final String title) {
        Problem problem = new Problem();
        problem.setDetail(detail);
        problem.setInstance("http://localhost:8084/orders");
        problem.setStatus(status.getStatusCode());
        problem.setTitle(title);

        throw new WebApplicationException(title,
                Response.status(status).entity(problem).build());
    }
}