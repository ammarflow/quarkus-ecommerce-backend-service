package edu.hm.dako.ecommerce;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * This class represents the balance of the shop in total and by individual {@link Transaction}.
 */
public class Balance {
    @JsonProperty("total")
    private double total;

    @JsonProperty("transactions")
    private List<Transaction> transactions;

    public double getTotal() {
        return total;
    }

    public void setTotal(final double total) {
        this.total = total;
    }

    public List<Transaction> getTransactions() {
        return transactions;
    }

    public void setTransactions(final List<Transaction> transactions) {
        this.transactions = transactions;
    }
}
