package edu.hm.dako.ecommerce;

import edu.hm.dako.PaymentServiceApi;
import edu.hm.dako.model.*;
import persistence.DBService;
import persistence.TransactionEntity;
import persistence.UserCreditEntity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import security.SecurityValidator;

import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * This class implements the REST endpoints described in the
 * src/main/resources/payment-openapi.yaml Open API specification.
 */
@ApplicationScoped
@Transactional
public class PaymentService implements PaymentServiceApi {
    private static final Logger LOGGER = Logger.getLogger(PaymentService.class.getName());

    private static final String ROLE_ADMIN = "webshopadmin";
    private static final String ROLE_CHECKOUT_SERVICE = "checkout-service";
    private static final String ROLE_CUSTOMER = "user";

    @Inject
    private DBService dbService;

    @Inject
    private SecurityValidator securityValidator;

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
     * Cancels an existing transaction and performs a refund of the credits.
     * This method implements the compensation logic for Phase 3. It ensures that
     * the transaction is marked as CANCELLED and the previously reserved or
     * deducted amount is added back to the user's credit balance.
     * <p>
     * Access is restricted to users with the Admin role.
     * </p>
     *
     * @param transactionId            The unique identifier (UUID) of the transaction to cancel.
     * @param authorizationHeaderValue The JWT Bearer token for authentication and admin authorization.
     * @throws WebApplicationException with 404 if the transaction is unknown,
     * or 403 if the user lacks admin permissions.
     */
    @Override
    public void cancelTransaction(UUID transactionId, final String authorizationHeaderValue) {
        securityValidator.validateToken(authorizationHeaderValue);
        securityValidator.ensureUserHasRole(ROLE_ADMIN);

        TransactionEntity transactionEntity = dbService.getTransaction(transactionId.toString());

        if (transactionEntity == null) {
            throwProblem(Response.Status.NOT_FOUND, "Not Found", "Transaction not found.");
            return;
        }

        if ("CANCELLED".equals(transactionEntity.getStatus())) {
            LOGGER.info("Transaction " + transactionId + " is already cancelled.");
            return;
        }

        UserCreditEntity creditEntity = dbService.getUserCredit(transactionEntity.getUserId());

        if (creditEntity != null) {
            double newBalance = creditEntity.getBalance() + transactionEntity.getAmount();
            creditEntity.setBalance(newBalance);
            dbService.updateUserCredit(creditEntity);
            LOGGER.info("Refunded " + transactionEntity.getAmount() + " to user " + transactionEntity.getUserId());
        } else {
            LOGGER.warning("User account not found for refund. Transaction marked cancelled anyway.");
        }

        transactionEntity.setStatus("CANCELLED");
        dbService.saveTransaction(transactionEntity);
    }

    /**
     * Creates a new payment transaction.
     * This method is called by the Checkout-Service (Phase: PREPARE).
     * It validates that the caller is the Checkout-Service and that the specified
     * user has sufficient credits.
     *
     * @param transaction              The transaction details including the user ID and amount.
     * @param authorizationHeaderValue The JWT Bearer token of the Checkout-Service.
     * @return The created Transaction object with its initial status.
     */
    @Override
    public Transaction createTransaction(final Transaction transaction, final String authorizationHeaderValue) {
        LOGGER.info("createTransaction called by Checkout-Service (Phase: PREPARE)");

        securityValidator.validateToken(authorizationHeaderValue);
        securityValidator.ensureUserHasRole(ROLE_CHECKOUT_SERVICE);

        if (transaction == null || transaction.getAmount() == null || transaction.getUserId() == null) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Transaction", "Transaction data or user ID is missing.");
            return null;
        }

        String targetUserId = transaction.getUserId().toString();

        double amount = transaction.getAmount();

        UserCreditEntity credit = dbService.getUserCredit(targetUserId);

        if (credit == null || credit.getBalance() < amount) {
            throwProblem(Response.Status.FORBIDDEN, "Insufficient Funds", "User does not have enough credits.");
            return null;
        }

        credit.setBalance(credit.getBalance() - amount);
        dbService.updateUserCredit(credit);

        String newTransactionId = UUID.randomUUID().toString();
        TransactionEntity entity = new TransactionEntity();
        entity.setTransactionId(newTransactionId);
        entity.setUserId(targetUserId);
        entity.setAmount(amount);
        entity.setStatus("PENDING");
        entity.setOrderId(null);

        dbService.saveTransaction(entity);

        return mapEntityToDto(entity);
    }

    /**
     * Retrieves the balance information.
     * Admins receive the total shop revenue and all transactions.
     * Customers receive their own current credit balance.
     *
     * @param authorizationHeaderValue The JWT Bearer token of the caller.
     * @return A Balance object containing the relevant financial data.
     */
    @Override
    public Balance getBalance(final String authorizationHeaderValue) {
        LOGGER.info("getBalance called");

        securityValidator.validateToken(authorizationHeaderValue);

        if (securityValidator.hasRole(ROLE_ADMIN)) {
            LOGGER.info("Admin Access: Returning total webshop revenue.");

            Double totalRevenue = dbService.getTotalRevenue();

            List<TransactionEntity> entities = dbService.getAllTransactions();

            Balance adminBalance = new Balance();
            adminBalance.setTotal(totalRevenue);
            adminBalance.setTransactions(entities.stream()
                    .map(this::mapEntityToDto)
                    .collect(Collectors.toList()));

            return adminBalance;
        }

        if (securityValidator.hasRole(ROLE_CUSTOMER)) {
            String userId = securityValidator.getUserIdFromToken();
            LOGGER.info("Customer Access: Fetching balance for user: " + userId);

            return dbService.getBalanceForUser(userId);
        }

        throwProblem(Response.Status.FORBIDDEN, "Access Denied", "No valid role found to access balance.");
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
    public void keycloakWebhook(final UserRegistration userRegistration, final String authorizationHeaderValue) {
        LOGGER.info("keycloakWebhook called");

        if (userRegistration == null) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Payload", "UserRegistration body is missing.");
            return;
        }

        UserRegistrationAuthDetails authDetails = userRegistration.getAuthDetails();
        if (authDetails == null || authDetails.getUserId() == null) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Payload", "Missing authDetails or userId.");
            return;
        }

        String userId = authDetails.getUserId().toString();

        if (dbService.getUserCreditReadOnly(userId) != null) {
            LOGGER.info("User " + userId + " already has an account. Skipping.");
            return;
        }

        double initialCredits = 1000.0;

        dbService.createUserAccount(userId, initialCredits);
        LOGGER.info("Initialized account for user " + userId + " with " + initialCredits + " credits.");
    }

    /**
     * Updates an existing transaction, typically to set the order ID and status to PAID.
     * Called by the Order-Service during the COMMIT phase.
     *
     * @param transactionId            The ID of the transaction to update.
     * @param transaction              The updated transaction data (contains orderId).
     * @param authorizationHeaderValue The JWT Bearer token.
     * @return The updated Transaction DTO.
     */
    @Override
    public Transaction updateTransaction(UUID transactionId, Transaction transaction, final String authorizationHeaderValue) {
        LOGGER.info("updateTransaction called (Phase: COMMIT) for ID: " + transactionId);

        securityValidator.validateToken(authorizationHeaderValue);

        TransactionEntity entity = dbService.getTransaction(transactionId.toString());
        if (entity == null) {
            throwProblem(Response.Status.NOT_FOUND, "Not Found", "Transaction unknown.");
            return null;
        }

        boolean isAdmin = securityValidator.hasRole(ROLE_ADMIN);
        boolean isOwner = entity.getUserId().equals(securityValidator.getUserIdFromToken());

        if (!isAdmin && !isOwner) {
            throwProblem(Response.Status.FORBIDDEN, "Access Denied", "No permission to update this transaction.");
        }

        if (transaction != null && transaction.getOrderId() != null) {
            entity.setOrderId(transaction.getOrderId().toString());
        }
        entity.setStatus("PAID");

        dbService.saveTransaction(entity);
        return mapEntityToDto(entity);
    }

    /**
     * Maps a database TransactionEntity to a Transaction DTO.
     * * @param entity The persistence entity.
     * @return The DTO for API responses.
     */
    private Transaction mapEntityToDto(TransactionEntity entity) {
        Transaction dto = new Transaction();
        if (entity.getTransactionId() != null) {
            dto.setTransactionId(UUID.fromString(entity.getTransactionId()));
        }
        if (entity.getUserId() != null) {
            dto.setUserId(UUID.fromString(entity.getUserId()));
        }
        dto.setAmount(entity.getAmount());
        dto.setStatus(entity.getStatus());

        if (entity.getOrderId() != null) {
            dto.setOrderId(UUID.fromString(entity.getOrderId()));
        }
        return dto;
    }
}
