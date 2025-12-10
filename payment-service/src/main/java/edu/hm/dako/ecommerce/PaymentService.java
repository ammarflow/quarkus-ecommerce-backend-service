package edu.hm.dako.ecommerce;

import edu.hm.dako.PaymentServiceApi;
import edu.hm.dako.model.Balance;
import edu.hm.dako.model.Problem;
import edu.hm.dako.model.Transaction;
import edu.hm.dako.model.UserRegistration;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

import java.util.UUID;
import java.util.logging.Logger;

/**
 * This class implements the REST endpoints described in the
 * src/main/resources/payment-openapi.yaml Open API specification.
 */
@ApplicationScoped
@Transactional
public class PaymentService implements PaymentServiceApi {
    private static final Logger LOGGER = Logger.getLogger(PaymentService.class.getName());

    private static final String ROLE_ADMIN = "webshopadmin";
    private static final String ROLE_ORDER_SERVICE = "order-service";
    private static final String ROLE_CUSTOMER = "user";

    @Inject
    private DBService dbService;

    @Inject
    SecurityValidator securityValidator;

    /**
     * Encapsulates the generation of a WebApplicationException with a standardized Problem JSON body.
     * This follows the best practices requested for error handling.
     *
     * @param status The HTTP status code to return.
     * @param title  A short, human-readable summary of the problem type.
     * @param detail A human-readable explanation specific to this occurrence of the problem.
     */
    private void throwProblem(final Response.Status status, final String title, final String detail) {
        Problem problem = new Problem();
        problem.setStatus(status.getStatusCode());
        problem.setTitle(title);
        problem.setDetail(detail);
        problem.setInstance("http://localhost:8081");

        throw new WebApplicationException(detail,
                Response.status(status)
                        .entity(problem)
                        .type("application/problem+json")
                        .build());
    }

    /**
     * Cancels a transaction (Refund).
     * This will be implemented in Phase 3.
     */
    @Override
    public void cancelTransaction(UUID transactionId, final String authorizationHeaderValue) {
        securityValidator.validateToken(authorizationHeaderValue);
        securityValidator.ensureUserHasRole(ROLE_ADMIN);

        throwProblem(Response.Status.NOT_IMPLEMENTED, "Not Implemented", "Feature coming in Phase 3");
    }

    /**
     * Creates a new payment transaction.
     * * Called by the Order-Service when a customer places an order.
     *
     * @param transaction              The transaction details sent by the client (contains revenue).
     * @param authorizationHeaderValue The JWT Bearer token.
     * @return The created Transaction object including the generated ID and status.
     */
    @Override
    public Transaction createTransaction(final Transaction transaction, final String authorizationHeaderValue) {
        LOGGER.info("createTransaction called");

        securityValidator.validateToken(authorizationHeaderValue);
        securityValidator.ensureUserHasRole(ROLE_ORDER_SERVICE);

        if (transaction == null || transaction.getAmount() == null) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Transaction", "Transaction body or amount is missing");
            return null;
        }

        double amount = transaction.getAmount();

        if (amount <= 0) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Format", "Amount must be positive.");
        }

        UUID userIdFromTransaction = transaction.getUserId();
        if (userIdFromTransaction == null) {
            throwProblem(Response.Status.BAD_REQUEST, "Missing User", "Transaction must contain a userId.");
            return null;
        }

        String userIdString = userIdFromTransaction.toString();

        UserCreditEntity credit = dbService.getUserCredit(userIdString);
        if (credit == null) {
            throwProblem(Response.Status.FORBIDDEN, "User Not Found", "No credit account found for this user.");
            return null;
        }

        double currentBalance = credit.getBalance();
        if (currentBalance < amount) {
            throwProblem(Response.Status.FORBIDDEN, "Insufficient Funds", "User has not enough credits.");
        }

        credit.setBalance(currentBalance - amount);
        dbService.updateUserCredit(credit);
        LOGGER.info("Credits updated. New balance for " + userIdString + ": " + credit.getBalance());

        String newTransactionId = UUID.randomUUID().toString();

        TransactionEntity entity = new TransactionEntity();
        entity.setTransactionId(newTransactionId);
        entity.setUserId(userIdString);
        entity.setAmount(amount);
        entity.setStatus("PAID");

        dbService.saveTransaction(entity);

        Transaction response = new Transaction();
        response.setTransactionId(UUID.fromString(newTransactionId));
        response.setUserId(userIdFromTransaction);
        response.setAmount(amount);
        response.setStatus(entity.getStatus());

        return response;
    }

    /**
     * Retrieves the balance for the calling user.
     * Can be called by the User directly (Frontend) or Admin.
     */
    @Override
    public Balance getBalance(final String authorizationHeaderValue) {
        LOGGER.info("getBalance called");

        securityValidator.validateToken(authorizationHeaderValue);

        boolean isAdmin = securityValidator.hasRole(ROLE_ADMIN);
        boolean isCustomer = securityValidator.hasRole(ROLE_CUSTOMER);

        if (!isAdmin && !isCustomer) {
            throwProblem(Response.Status.FORBIDDEN, "Access Denied", "Insufficient permissions to view balance.");
        }

        String userId = securityValidator.getUserIdFromToken();

        return dbService.getBalanceForUser(userId);
    }

    /**
     * Handles the Keycloak Webhook for user registration.
     * Initializes the user's credit balance internally since Keycloak does not send credit information.
     *
     * @param userRegistration         The payload sent by Keycloak (containing userId, email, etc.).
     * @param authorizationHeaderValue The authorization header (optional validation).
     */
    @Override
    public void keycloakWebhook(final UserRegistration userRegistration, String authorizationHeaderValue) {
        LOGGER.info("keycloakWebhook called");

        securityValidator.validateToken(authorizationHeaderValue);
        securityValidator.ensureUserHasRole(ROLE_ADMIN);

        if (userRegistration == null) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Payload", "UserRegistration body is missing.");
        }

        var authDetails = userRegistration != null ? userRegistration.getAuthDetails() : null;
        if (authDetails == null || authDetails.getUserId() == null) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Payload", "Missing authDetails or userId.");
            return;
        }

        String userId = String.valueOf(authDetails.getUserId());

        if (dbService.getUserCredit(userId) != null) {
            LOGGER.info("User " + userId + " already has an account. Skipping.");
            return;
        }

        double initialCredits = 0.0;

        dbService.createUserAccount(userId, initialCredits);
        LOGGER.info("Initialized account for user " + userId + " with " + initialCredits + " credits.");
    }

    /**
     * Updates an existing transaction (e.g., linking an Order ID).
     * This will be implemented in Phase 3.
     */
    @Override
    public Transaction updateTransaction(UUID transactionId, Transaction transaction, final String authorizationHeaderValue) {
        securityValidator.validateToken(authorizationHeaderValue);
        securityValidator.ensureUserHasRole(ROLE_ORDER_SERVICE);

        throwProblem(Response.Status.NOT_IMPLEMENTED, "Not Implemented", "Feature coming in Phase 3");
        return null;
    }
}
