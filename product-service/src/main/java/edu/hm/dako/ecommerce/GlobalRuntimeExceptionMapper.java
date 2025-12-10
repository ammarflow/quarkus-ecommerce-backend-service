package edu.hm.dako.ecommerce;

import edu.hm.dako.model.Problem;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Global safety net that catches unexpected runtime errors and converts them into a 500 Internal Server Error.
 * It ensures that custom WebApplicationExceptions (like 400 Bad Request) are passed through unchanged.
 */
@Provider
public class GlobalRuntimeExceptionMapper implements ExceptionMapper<RuntimeException> {

    private static final Logger LOGGER = Logger.getLogger(GlobalRuntimeExceptionMapper.class.getName());

    /**
     * Maps unexpected RuntimeExceptions to a HTTP 500 response, unless it is already a managed WebApplicationException.
     *
     * @param exception The runtime exception that occurred.
     * @return A Response object appropriate for the error type.
     */
    @Override
    public Response toResponse(RuntimeException exception) {
        // If we threw a specific API error (e.g. 404 Not Found using throwProblem), let it pass through.
        if (exception instanceof WebApplicationException) {
            return ((WebApplicationException) exception).getResponse();
        }

        LOGGER.log(Level.SEVERE, "Unexpected Server Error", exception);

        Problem problem = new Problem();
        problem.setStatus(Response.Status.INTERNAL_SERVER_ERROR.getStatusCode());
        problem.setTitle("Internal Error");
        problem.setDetail("An unexpected error occurred. Please contact support.");
        problem.setInstance("/product-service");

        return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .type("application/problem+json")
                .entity(problem)
                .build();
    }
}