package edu.hm.dako.ecommerce.messaging;

import java.io.Serial;

/**
 * Checked exception thrown when publishing a basket event fails.
 */
public class BasketPublishException extends Exception {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates a new exception with the given message.
     *
     * @param message the error message
     */
    public BasketPublishException(final String message) {
        super(message);
    }

    /**
     * Creates a new exception with the given message and cause.
     *
     * @param message the error message
     * @param cause   the underlying cause
     */
    public BasketPublishException(final String message, final Throwable cause) {
        super(message, cause);
    }
}