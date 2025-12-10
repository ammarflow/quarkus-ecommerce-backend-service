package edu.hm.dako.ecommerce;

import edu.hm.dako.model.Problem;
import jakarta.persistence.PersistenceException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Global handler that catches database interaction errors (e.g., connection timeouts)
 * and converts them into a 503 Service Unavailable response.
 */
@Provider
public class PersistenceExceptionMapper implements ExceptionMapper<PersistenceException> {

    private static final Logger LOGGER = Logger.getLogger(PersistenceExceptionMapper.class.getName());

    /**
     * Maps the PersistenceException to a standardized HTTP 503 response.
     *
     * @param exception The database exception that occurred.
     * @return A Response object containing the error details in JSON format.
     */
    @Override
    public Response toResponse(final PersistenceException exception) {
        LOGGER.log(Level.SEVERE, "Database interaction failed", exception);

        Problem problem = new Problem();
        problem.setStatus(Response.Status.SERVICE_UNAVAILABLE.getStatusCode());
        problem.setTitle("Service Unavailable");
        problem.setDetail("Database access failed. Please try again later.");
        problem.setInstance("/product-service");

        return Response.status(Response.Status.SERVICE_UNAVAILABLE)
                .type("application/problem+json")
                .entity(problem)
                .build();
    }
}
