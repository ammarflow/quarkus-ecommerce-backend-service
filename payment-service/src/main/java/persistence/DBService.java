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
     * Calculates the total revenue of the webshop by summing all transaction amounts.
     * Uses a direct JPQL query for performance.
     *
     * @return The sum of all transaction amounts, or 0.0 if no transactions exist.
     */
    public Double getTotalRevenue() {
        Double sum = em.createQuery("SELECT SUM(t.amount) FROM TransactionEntity t", Double.class)
                .getSingleResult();

        return (sum != null) ? sum : 0.0;
    }

    /**
     * Retrieves all transactions from the database.
     * Used by Admin to see transaction history.
     *
     * @return List of all TransactionEntities.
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
     * Retrieves a user's credit account with a PESSIMISTIC_WRITE lock.
     * This prevents race conditions during payment processing.
     *
     * @param userId The unique identifier of the user.
     * @return The UserCreditEntity entity.
     */
    public UserCreditEntity getUserCredit(final String userId) {
        Map<String, Object> properties = new HashMap<>();
        properties.put("jakarta.persistence.lock.timeout", 5000L);

        return em.find(UserCreditEntity.class, userId, LockModeType.PESSIMISTIC_WRITE, properties);
    }

    /**
     * Retrieves user credit (for read-only access).
     *
     * @param userId The unique identifier.
     * @return The entity or null.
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
     * Persists a new payment transaction record to the database.
     *
     * @param transactionEntity The transaction entity details to be saved.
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
     * Helper method to convert credit entity data into a Balance DTO.
     *
     * @param userId The unique identifier of the user.
     * @return The Balance object containing the total credits.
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
     * Initializes a user account via webhook.
     * * @param userId The unique identifier of the user.
     * @param initialCredits The initial credits to assign (defaults to 0.0 if null).
     */
    @Transactional
    public void createUserAccount(final String userId, final Double initialCredits) {
        createUserCredit(userId, initialCredits != null ? initialCredits : 0.0);
    }

    /**
     * Retrieves a specific transaction by its business ID.
     * * @param transactionId The UUID of the transaction as a string.
     * @return The TransactionEntity or null if not found.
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
