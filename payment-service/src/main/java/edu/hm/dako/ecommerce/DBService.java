package edu.hm.dako.ecommerce;

import edu.hm.dako.model.Balance;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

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
     * Creates a new credit account for a user with an initial balance.
     * The new entity is persisted to the database.
     *
     * @param userId         The unique identifier of the user.
     * @param initialBalance The starting balance for the user.
     */
    public void createUserCredit(final String userId, final double initialBalance) {
        UserCreditEntity credit = new UserCreditEntity(userId, initialBalance);
        em.persist(credit);
    }

    /**
     * Retrieves a user's credit account by their User ID.
     * Uses the EntityManager to find the entity by its primary key.
     *
     * @param userId The unique identifier of the user (Primary Key).
     * @return The UserCreditEntity entity if found, otherwise null.
     */
    public UserCreditEntity getUserCredit(final String userId) {
        return em.find(UserCreditEntity.class, userId);
    }

    /**
     * Updates an existing user credit account in the database.
     * Merges the state of the provided entity into the current persistence context.
     *
     * @param credit The UserCreditEntity entity containing the updated balance.
     */
    public void updateUserCredit(final UserCreditEntity credit) {
        em.merge(credit);
    }

    /**
     * Persists a new payment transaction record to the database.
     *
     * @param transactionEntity The transaction entity details to be saved.
     */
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
        UserCreditEntity credit = getUserCredit(userId);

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
