package edu.hm.dako.ecommerce;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Mapper class to convert payment-related entities from the Payment Service
 * to the local frontend DTO models.
 */
@ApplicationScoped
public class AggregationPaymentMapper {

    /**
     * Safely rounds a Double value to two decimal places.
     * Prevents NullPointerExceptions by checking for null before unboxing.
     *
     * @param value The value to round (can be null).
     * @return Rounded double or 0.0 if input was null.
     */
    private double round(final Double value) {
        if (value == null) {
            return 0.0;
        }
        return Math.round(value * 100.0) / 100.0;
    }

    /**
     * Maps the balance model from the payment client to the local frontend model.
     *
     * @param clientBalance The balance object received from the Payment Service.
     * @return A mapped local {@link Balance} object, or null if the input was null.
     */
    public Balance toLocalBalance(final edu.hm.dako.payment.model.Balance clientBalance) {
        if (clientBalance == null) {
            return null;
        }

        final Balance balance = new Balance();
        balance.setTotal(round(clientBalance.getTotal()));

        final List<Transaction> localTransactions = new ArrayList<>();
        if (clientBalance.getTransactions() != null) {
            for (edu.hm.dako.payment.model.Transaction clientTx : clientBalance.getTransactions()) {
                localTransactions.add(mapTransaction(clientTx));
            }

            Collections.reverse(localTransactions);
        }
        balance.setTransactions(localTransactions);
        return balance;
    }

    /**
     * Maps a single transaction. Replaces hardcoded values with dynamic data
     * and implements refund detection logic.
     *
     * @param clientTx The transaction from the payment client.
     * @return The mapped local {@link Transaction} object.
     */
    private Transaction mapTransaction(final edu.hm.dako.payment.model.Transaction clientTx) {
        final Transaction localTx = new Transaction();

        if (clientTx.getOrderId() != null) {
            localTx.setOrderId(clientTx.getOrderId().toString());
        } else {
            localTx.setOrderId("No Order ID");
        }

        localTx.setCustomerId(clientTx.getUserId().toString());

        double amount = round(clientTx.getAmount());
        if ("CANCELLED".equals(clientTx.getStatus()) && amount > 0) {
            amount = -amount;
        }

        localTx.setRevenue(amount);
        return localTx;
    }
}
