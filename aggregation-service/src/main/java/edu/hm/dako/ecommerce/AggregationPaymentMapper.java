package edu.hm.dako.ecommerce;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class AggregationPaymentMapper {

    /**
     * Mapper das Balance-Modell des Payment-Clients auf das lokale Frontend-Modell.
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

    private Transaction mapTransaction(final edu.hm.dako.payment.model.Transaction clientTx) {
        final Transaction localTx = new Transaction();
        localTx.setOrderId(1);
        localTx.setCustomerId(clientTx.getUserId().toString());
        localTx.setRevenue(clientTx.getAmount());
        return localTx;
    }
}