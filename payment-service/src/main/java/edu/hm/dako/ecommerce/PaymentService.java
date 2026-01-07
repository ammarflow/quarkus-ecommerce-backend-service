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
    private static final String ROLE_ORDER_SERVICE = "order-service";
    private static final String ROLE_CUSTOMER = "user";

    private static final String STATUS_CANCELLED = "CANCELLED";
    private static final String STATUS_PAID = "PAID";
    private static final String STATUS_PENDING = "PENDING";

    @Inject
    private DBService dbService;

    @Inject
    private SecurityValidator securityValidator;

    /**
     * Rounds a currency value to exactly two decimal places.
     *
     * @param value The raw double value.
     * @return Rounded value.
     */
    private double round(final double value) {
        return Math.round(value * 100.0) / 100.0;
    }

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
     * Cancels an existing transaction and refunds the deducted amount to the user's credit balance.
     * Marks the transaction status as CANCELLED.
     * Access: Restricted to Admins.
     *
     * @param transactionId            The UUID of the transaction to cancel.
     * @param authorizationHeaderValue JWT Bearer token.
     */
    @Override
    public void cancelTransaction(final UUID transactionId, final String authorizationHeaderValue) {
        securityValidator.validateToken(authorizationHeaderValue);

        if (!securityValidator.hasRole(ROLE_ORDER_SERVICE) && !securityValidator.hasRole(ROLE_CHECKOUT_SERVICE)) {
            throwProblem(Response.Status.FORBIDDEN, "Access Denied", "Required role: order-service or checkout-service");
        }

        TransactionEntity transactionEntity = dbService.getTransaction(transactionId.toString());
        if (transactionEntity == null) {
            throwProblem(Response.Status.NOT_FOUND, "Not Found", "Transaction unknown.");
            return;
        }

        if (STATUS_CANCELLED.equals(transactionEntity.getStatus())) {
            LOGGER.info("Action skipped: Transaction " + transactionId + " is already CANCELLED.");
            return;
        }

        UserCreditEntity creditEntity = dbService.getUserCredit(transactionEntity.getUserId());
        if (creditEntity != null) {
            double newBalance = round(creditEntity.getBalance() + transactionEntity.getAmount());
            creditEntity.setBalance(newBalance);
            dbService.updateUserCredit(creditEntity);
            LOGGER.info("[TRANSACTION UPDATE] Status: CANCELLED | ID: " + transactionId
                    + " | User: " + transactionEntity.getUserId()
                    + " | Refunded: " + transactionEntity.getAmount()
                    + " | New Total Balance: " + creditEntity.getBalance());
        }

        transactionEntity.setStatus(STATUS_CANCELLED);
        dbService.saveTransaction(transactionEntity);
    }

    /**
     * Creates a new payment transaction and deducts the amount from the user's balance.
     * This represents the PREPARE phase of the checkout process.
     * Access: Restricted to the Checkout-Service.
     *
     * @param transaction              Transaction details (userId, amount).
     * @param authorizationHeaderValue JWT Bearer token.
     * @return The created Transaction object with status PENDING.
     */
    @Override
    public Transaction createTransaction(final Transaction transaction, final String authorizationHeaderValue) {
        LOGGER.info("createTransaction called by Checkout-Service (Phase: PREPARE)");

        securityValidator.validateToken(authorizationHeaderValue);
        securityValidator.ensureUserHasRole(ROLE_CHECKOUT_SERVICE);

        if (transaction == null || transaction.getAmount() == null || transaction.getUserId() == null) {
            throwProblem(Response.Status.BAD_REQUEST, "Invalid Transaction", "Missing data.");
            return null;
        }

        String targetUserId = transaction.getUserId().toString();
        double amount = round(transaction.getAmount());

        UserCreditEntity credit = dbService.getUserCredit(targetUserId);
        if (credit == null || credit.getBalance() < amount) {
            throwProblem(Response.Status.FORBIDDEN, "Insufficient Funds", "User does not have enough credits.");
            return null;
        }

        credit.setBalance(round(credit.getBalance() - amount));
        dbService.updateUserCredit(credit);

        TransactionEntity entity = new TransactionEntity();
        entity.setTransactionId(UUID.randomUUID().toString());
        entity.setUserId(targetUserId);
        entity.setAmount(amount);
        entity.setStatus(STATUS_PENDING);

        dbService.saveTransaction(entity);

        LOGGER.info("[TRANSACTION START] Status: PENDING"
                + " | User: " + targetUserId
                + " | Price: " + amount
                + " | Remaining Credits: " + credit.getBalance());

        return mapEntityToDto(entity);
    }

    /**
     * Provides financial balance reports. Admins see the shop's total revenue
     * and all transactions. Customers see their own current balance.
     *
     * @param authorizationHeaderValue JWT Bearer token.
     * @return Balance object with total and transaction list.
     */
    @Override
    public Balance getBalance(final String authorizationHeaderValue) {
        LOGGER.info("[REPORT] getBalance called - Fetching latest transaction logs.");
        securityValidator.validateToken(authorizationHeaderValue);

        if (securityValidator.hasRole(ROLE_ADMIN)) {
            Balance adminBalance = new Balance();
            adminBalance.setTotal(round(dbService.getTotalRevenue()));

            List<TransactionEntity> allTransactions = dbService.getAllTransactions();
            LOGGER.info("Financial Audit: Found " + allTransactions.size() + " total transactions in history.");

            adminBalance.setTransactions(allTransactions.stream()
                    .map(this::mapEntityToDto).collect(Collectors.toList()));
            return adminBalance;
        }

        if (securityValidator.hasRole(ROLE_CUSTOMER)) {
            String userId = securityValidator.getUserIdFromToken();
            return dbService.getBalanceForUser(userId);
        }

        throwProblem(Response.Status.FORBIDDEN, "Access Denied", "No valid role.");
        return null;
    }

    /**
     * Processes user registration webhooks from Keycloak.
     * Initializes a user's credit balance with 1000.0 credits if they do not exist.
     *
     * @param userRegistration         Payload containing user details.
     * @param authorizationHeaderValue JWT Bearer token.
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

        double initialCredits = round(1000.0);

        dbService.createUserAccount(userId, initialCredits);
        LOGGER.info("Initialized account for user " + userId + " with " + initialCredits + " credits.");
    }

    /**
     * Finalizes a pending transaction by setting the order ID and marking it as PAID.
     * Represents the COMMIT phase of the checkout process.
     * Access: Restricted to Order-Service or Admins.
     *
     * @param transactionId            The UUID of the transaction to finalize.
     * @param transaction              Payload containing the orderId.
     * @param authorizationHeaderValue JWT Bearer token.
     * @return Updated Transaction DTO.
     */
    @Override
    public Transaction updateTransaction(final UUID transactionId, final Transaction transaction, final String authorizationHeaderValue) {
        LOGGER.info("updateTransaction called (Phase: COMMIT) for ID: " + transactionId);
        securityValidator.validateToken(authorizationHeaderValue);
        securityValidator.ensureUserHasRole(ROLE_ORDER_SERVICE);

        TransactionEntity entity = dbService.getTransaction(transactionId.toString());

        if (entity == null) {
            throwProblem(Response.Status.NOT_FOUND, "Not Found", "Transaction unknown.");
            return null;
        }

        if (transaction != null && transaction.getOrderId() != null) {
            entity.setOrderId(transaction.getOrderId().toString());
        }
        entity.setStatus(STATUS_PAID);

        dbService.saveTransaction(entity);

        LOGGER.info("[TRANSACTION UPDATE] Status: PAID | ID: " + transactionId
                + " | Action: Linked to Order " + entity.getOrderId());

        return mapEntityToDto(entity);
    }

    /**
     * Maps a database entity to an API DTO. Ensures all amounts are rounded.
     *
     * @param entity The persistence entity.
     * @return The DTO for API responses.
     */
    private Transaction mapEntityToDto(final TransactionEntity entity) {
        Transaction dto = new Transaction();
        dto.setTransactionId(UUID.fromString(entity.getTransactionId()));
        dto.setUserId(UUID.fromString(entity.getUserId()));
        dto.setAmount(round(entity.getAmount()));
        dto.setStatus(entity.getStatus());

        if (entity.getOrderId() != null) {
            dto.setOrderId(UUID.fromString(entity.getOrderId()));
        }
        return dto;
    }
}
