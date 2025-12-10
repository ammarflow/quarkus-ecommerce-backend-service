package edu.hm.dako.ecommerce;

import edu.hm.dako.PaymentServiceApi;
import edu.hm.dako.model.Balance;
import edu.hm.dako.model.Problem;
import edu.hm.dako.model.Transaction;
import edu.hm.dako.model.UserRegistration;
import io.quarkus.security.identity.SecurityIdentity;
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

    @Inject
    private DBService dbService;

    @Inject
    private SecurityIdentity identity;

    @Inject
    private SecurityValidator securityValidator;

    private static final String ROLE_ADMIN = "webshopadmin";
    private static final String ROLE_ORDER_SERVICE = "order-service";
    private static final String ROLE_CUSTOMER = "user";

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
     * Safely extracts the User ID from the SecurityContext/Token.
     *
     * @return The User ID extracted from the JWT token.
     * @throws WebApplicationException if the user is anonymous or the ID is missing.
     */
    private String getCurrentUserId() {
        if (identity.isAnonymous()) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "User is not logged in.");
        }
        String userId = identity.getPrincipal().getName();
        if (userId == null) {
            throwProblem(Response.Status.UNAUTHORIZED, "Unauthorized", "Token contains no user ID.");
        }
        return userId;
    }

    private void validateToken(final String authorizationHeaderValue) {
        LOGGER.info("Validating token...");
        if (authorizationHeaderValue == null || !authorizationHeaderValue.startsWith("Bearer ")) {
            throwProblem(Response.Status.UNAUTHORIZED, "Missing Token", "No valid Bearer token provided.");
        }
    }

    /**
     * Cancels a transaction (Refund).
     * This will be implemented in Phase 3.
     */
    @Override
    public void cancelTransaction(UUID transactionId, final String authorizationHeaderValue) {
        validateToken(authorizationHeaderValue);
        // Logic for Phase 3:
        // 1. Find transaction
        // 2. Check if user is authorized
        // 3. Create new Refund-Transaction (negative amount)
        // 4. Refund credits to user
    }

    /**
     * Creates a new payment transaction.
     *
     * @param transaction              The transaction details sent by the client (contains revenue).
     * @param authorizationHeaderValue The JWT Bearer token.
     * @return The created Transaction object including the generated ID and status.
     */
    @Override
    public Transaction createTransaction(final Transaction transaction, final String authorizationHeaderValue) {
        validateToken(authorizationHeaderValue);

        String customerId = getCurrentUserId();

        Double amountWrapper = transaction.getAmount();

        double amount = (amountWrapper != null) ? amountWrapper : 0.0;

        if (amount <= 0) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Format", "Amount must be positive.");
        }

        UserCreditEntity credit = dbService.getUserCredit(customerId);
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

        TransactionEntity entity = new TransactionEntity();
        entity.setTransactionId(UUID.randomUUID().toString());
        entity.setUserId(customerId);
        entity.setAmount(amount);
        entity.setStatus("PAID");
        dbService.saveTransaction(entity);

        Transaction response = new Transaction();
        response.setTransactionId(UUID.fromString(entity.getTransactionId()));
        response.setUserId(UUID.fromString(customerId));
        response.setAmount(entity.getAmount());
        response.setStatus(entity.getStatus());

        return response;
    }

    /**
     * Retrieves the total balance and transactions (Admin only).
     * This will be implemented in Phase 3.
     */
    @Override
    public Balance getBalance(final String authorizationHeaderValue) {
        securityValidator.validateToken(authorizationHeaderValue);
        // Logic for Phase 3: Admin Role Check & Balance Calculation
        if (!securityValidator.hasRole(authorizationHeaderValue, ROLE_ADMIN) &&
                !securityValidator.hasRole(authorizationHeaderValue, ROLE_CUSTOMER)) {
        }

        String userId = securityValidator.getUserIdFromToken(authorizationHeaderValue);
        return dbService.getBalanceForUser(userId);
        throwProblem(Response.Status.NOT_IMPLEMENTED, "Not Implemented", "Feature coming in Phase 3");
        return null;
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
        if (userRegistration.getAuthDetails() == null) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Payload", "Missing userId in webhook.");
        }

        String userId = userRegistration.getAuthDetails().toString();
        LOGGER.info("Webhook received for User: " + userId);

        if (dbService.getUserCredit(userId) == null) {
            double initialCredits = 300.00;
            dbService.createUserCredit(userId, initialCredits);
            LOGGER.info("Initialized " + initialCredits + " credits for user " + userId);
        } else {
            LOGGER.info("User already exists, skipping initialization.");
        }
    }

    /**
     * Updates an existing transaction (e.g., linking an Order ID).
     * This will be implemented in Phase 3.
     */
    @Override
    public Transaction updateTransaction(UUID transactionId, Transaction transaction, final String authorizationHeaderValue) {
        validateToken(authorizationHeaderValue);
        // Logic for Phase 3:
        // 1. Find transaction by ID
        // 2. Read transaction.getOrderId()
        // 3. Update Entity and save
        // 4. Return updated DTO
        return null;
    }
}
