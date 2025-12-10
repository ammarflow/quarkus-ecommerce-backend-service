package edu.hm.dako.ecommerce;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Represents a user's credit account entity in the database.
 * This class maps to the "user_credits" table and stores the current
 * balance for a specific user.
 */
@Entity
@Table(name = "user_credits")
public class UserCreditEntity {
    @Id
    private String userId;
    private double balance;

    /**
     * Default constructor required by JPA.
     */
    public UserCreditEntity() {
    }

    /**
     * Convenience constructor to create a new user credit instance.
     *
     * @param userId  The unique identifier of the user.
     * @param balance The initial balance to set.
     */
    public UserCreditEntity(final String userId, final double balance) {
        this.userId = userId;
        this.balance = balance;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(final String userId) {
        this.userId = userId;
    }

    public double getBalance() {
        return balance;
    }

    public void setBalance(final double balance) {
        this.balance = balance;
    }
}
