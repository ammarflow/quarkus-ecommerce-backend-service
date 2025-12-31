package persistence;

import edu.hm.dako.model.Balance;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * This service can be used to interact with an in-memory relational database called H2.
 * It provides methods for managing user credits and transaction records.
 */
@ApplicationScoped
public class DBService {

    /**
     * The EntityManager is an interface defined by the Java Persistence API (JPA)
     * specification to interact with relational database. In our case it is used
     * to interact with the H2 in-memory database.
     */
    @Inject
    private EntityManager em;

    /**
     * Calculates the total revenue of the webshop by summing the amounts of all successful transactions.
     * Only transactions with the status 'PAID' are included. Cancelled or pending transactions are ignored.
     * The result is rounded to two decimal places.
     *
     * @return The sum of all 'PAID' transaction amounts, or 0.0 if none exist.
     */
    public Double getTotalRevenue() {
        Double sum = em.createQuery(
                        "SELECT SUM(t.amount) FROM TransactionEntity t WHERE t.status = 'PAID'",
                        Double.class)
                .getSingleResult();

        return (sum != null) ? Math.round(sum * 100.0) / 100.0 : 0.0;
    }

    /**
     * Retrieves all transaction records from the database.
     * Typically used by administrators to review the full transaction history.
     *
     * @return A list containing all TransactionEntity objects.
     */
    public List<TransactionEntity> getAllTransactions() {
        return em.createQuery("SELECT t FROM TransactionEntity t", TransactionEntity.class)
                .getResultList();
    }

    /**
     * Creates a new credit account for a user with an initial balance.
     * The new entity is persisted to the database.
     *
     * @param userId         The unique identifier of the user.
     * @param initialBalance The starting balance for the user.
     */
    @Transactional
    public void createUserCredit(final String userId, final double initialBalance) {
        UserCreditEntity credit = new UserCreditEntity(userId, initialBalance);
        em.persist(credit);
    }

    /**
     * Retrieves a user's credit entity using a PESSIMISTIC_WRITE lock.
     * This lock ensures that no other process can modify the balance simultaneously,
     * preventing race conditions during payment preparation.
     *
     * @param userId The unique identifier of the user.
     * @return The locked UserCreditEntity.
     */
    public UserCreditEntity getUserCredit(final String userId) {
        Map<String, Object> properties = new HashMap<>();
        properties.put("jakarta.persistence.lock.timeout", 5000L);

        return em.find(UserCreditEntity.class, userId, LockModeType.PESSIMISTIC_WRITE, properties);
    }

    /**
     * Retrieves a user's credit for read-only purposes (no lock).
     *
     * @param userId The unique identifier of the user.
     * @return The UserCreditEntity or null if not found.
     */
    public UserCreditEntity getUserCreditReadOnly(final String userId) {
        return em.find(UserCreditEntity.class, userId);
    }

    /**
     * Updates an existing user credit account in the database.
     *
     * @param credit The UserCreditEntity entity containing the updated balance.
     */
    @Transactional
    public void updateUserCredit(final UserCreditEntity credit) {
        em.merge(credit);
    }

    /**
     * Saves or updates a transaction record in the database.
     *
     * @param transactionEntity The transaction details to persist.
     */
    @Transactional
    public void saveTransaction(final TransactionEntity transactionEntity) {
        if (transactionEntity.getId() != null) {
            em.merge(transactionEntity);
        } else {
            em.persist(transactionEntity);
        }
    }

    /**
     * Retrieves the current balance for a specific user and wraps it in a Balance DTO.
     *
     * @param userId The unique identifier of the user.
     * @return A Balance object containing the user's total credits.
     */
    public Balance getBalanceForUser(final String userId) {
        UserCreditEntity credit = getUserCreditReadOnly(userId);

        Balance balance = new Balance();
        if (credit != null) {
            balance.setTotal(credit.getBalance());
        } else {
            balance.setTotal(0.0);
        }
        return balance;
    }

    /**
     * Initializes a new user account with initial credits.
     *
     * @param userId         The unique identifier of the user.
     * @param initialCredits The amount of credits to grant initially.
     */
    @Transactional
    public void createUserAccount(final String userId, final Double initialCredits) {
        createUserCredit(userId, initialCredits != null ? initialCredits : 0.0);
    }

    /**
     * Finds a specific transaction by its business UUID (transactionId field).
     *
     * @param transactionId The UUID string of the transaction.
     * @return The TransactionEntity or null if no match is found.
     */
    public TransactionEntity getTransaction(final String transactionId) {
        try {
            return em.createQuery("SELECT t FROM TransactionEntity t WHERE t.transactionId = :tid", TransactionEntity.class)
                    .setParameter("tid", transactionId)
                    .getSingleResult();
        } catch (jakarta.persistence.NoResultException e) {
            return null;
        }
    }
}
