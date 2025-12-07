package edu.hm.dako.ecommerce;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.util.List;

/**
 * This service can be used to interact with an in-memory relational database called H2.
 */
@Transactional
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
     * Creates a new credit entry for a user with an initial balance.
     * This is typically called when a user is registered via the Keycloak webhook.
     *
     * @param userId The unique identifier of the user (from Keycloak).
     * @param initialBalance The starting credit amount for the user.
     */
    public void createUserCredit(String userId, double initialBalance) {
        UserCredit credit = new UserCredit(userId, initialBalance);
        em.persist(credit);
    }

    /**
     * Retrieves the credit information for a specific user.
     *
     * @param userId The unique identifier of the user.
     * @return The UserCredit entity if found, otherwise null.
     */
    public UserCredit getUserCredit(String userId) {
        return em.find(UserCredit.class, userId);
    }

    /**
     * Updates an existing user credit entry in the database.
     * This is used to persist changes to the balance after a transaction or refund.
     *
     * @param credit The UserCredit entity with the updated balance.
     */
    public void updateUserCredit(UserCredit credit) {
        em.merge(credit);
    }

    /**
     * Persists a new payment transaction record to the database.
     * This entity stores the history of a payment (not to be confused with the API DTO).
     *
     * @param transaction The PaymentTransactionEntity to be saved.
     */
    public void saveTransaction(PaymentTransactionEntity transaction) {
        em.persist(transaction);
    }

    /**
     * Retrieves all payment transactions stored in the database.
     * This method is primarily used for administrative purposes or balance calculation.
     *
     * @return A list of all PaymentTransactionEntity objects.
     */
    public List<PaymentTransactionEntity> getAllTransactions() {
        return em.createQuery("SELECT t  FROM PaymentTransactionEntity t", PaymentTransactionEntity.class).getResultList();
    }

    /**
     * Finds a transaction by its public UUID string (transactionId).
     * * @param transactionId The public UUID string of the transaction.
     * @return The PaymentTransactionEntity if found, otherwise null.
     */
    public PaymentTransactionEntity findTransactionByPublicId(String transactionId) {
        return em.createQuery("SELECT t FROM PaymentTransactionEntity t WHERE t.transactionId = :tid", PaymentTransactionEntity.class)
                .setParameter("tid", transactionId)
                .getResultStream().findFirst().orElse(null);
    }

}