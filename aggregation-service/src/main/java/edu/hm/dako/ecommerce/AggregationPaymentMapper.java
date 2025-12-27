package edu.hm.dako.ecommerce;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.ArrayList;
import java.util.List;

/**
 * Mapper class to convert payment-related entities from the Payment Service
 * to the local frontend DTO models.
 */
@ApplicationScoped
public class AggregationPaymentMapper {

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
        balance.setTotal(clientBalance.getTotal() != null ? clientBalance.getTotal() : 0.0);

        final List<Transaction> localTransactions = new ArrayList<>();
        if (clientBalance.getTransactions() != null) {
            for (edu.hm.dako.payment.model.Transaction clientTx : clientBalance.getTransactions()) {
                localTransactions.add(mapTransaction(clientTx));
            }
        }
        balance.setTransactions(localTransactions);
        return balance;
    }

    /**
     * Helper method to map a single transaction entity.
     *
     * @param clientTx The transaction from the payment client.
     * @return The mapped local {@link Transaction} object.
     */
    private Transaction mapTransaction(final edu.hm.dako.payment.model.Transaction clientTx) {
        final Transaction localTx = new Transaction();
        localTx.setOrderId(1);
        localTx.setCustomerId(clientTx.getUserId().toString());
        localTx.setRevenue(clientTx.getAmount());
        return localTx;
    }
}