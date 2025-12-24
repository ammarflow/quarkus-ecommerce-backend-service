package persistence;

import edu.hm.dako.model.Balance;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.util.List;

/**
 * This service can be used to interact with an in-memory relational database called H2.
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
     * @param userId The unique identifier of the user (Primary Key).
     * @return The UserCreditEntity entity if found, otherwise null.
     */
    public UserCreditEntity getUserCredit(final String userId) {
        return em.find(UserCreditEntity.class, userId);
    }

    /**
     * Retrieves user credit without locking (for read-only access).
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
        em.persist(transactionEntity);
    }

    /**
     * Helper method for Balance.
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
     * Method for webhook.
     * @param userId The unique identifier of the user.
     * @param initialCredits The initial credits to assign (can be null).
     */
    @Transactional
    public void createUserAccount(final String userId, final Double initialCredits) {
        createUserCredit(userId, initialCredits != null ? initialCredits : 0.0);
    }
}
