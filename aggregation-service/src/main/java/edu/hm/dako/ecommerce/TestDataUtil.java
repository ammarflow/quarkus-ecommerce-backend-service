package edu.hm.dako.ecommerce;

import org.apache.commons.lang3.RandomStringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * This utility is only used as a starting point before the real backend services
 * are connected to the FrontendService. Once the real backend services are connected,
 * this class can be deleted.
 */
public class TestDataUtil {

    /**
     * Generates a simple test order as long as the order service is not ready.
     *
     * @return - a test order instance.
     */
    public static Order generateTestOrder() {
        Order order = new Order();
        // to generate random values
        Random javaRandom = new Random();
        order.setOrderId(String.valueOf(javaRandom.nextInt(1000)));
        order.setUserId(String.valueOf(javaRandom.nextInt(1000)));

        List<OrderItem> orderItems = new ArrayList<>();

        OrderItem orderItem1 = new OrderItem();
        orderItem1.setProductId(RandomStringUtils.randomAlphanumeric(10));
        orderItem1.setName("Running shoes");
        orderItem1.setQuantity(javaRandom.nextInt(50));
        // Preis gerundet auf 2 Nachkommastellen
        orderItem1.setPrice(BigDecimal.valueOf(javaRandom.nextDouble() * 100.00).
                setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
        orderItem1.setShortDesc("Run as fast as you can");
        orderItem1.setDescription("These shoes will help you get to your best speed.");
        orderItem1.setType("SNEAKER");

        orderItems.add(orderItem1);

        OrderItem orderItem2 = new OrderItem();
        orderItem2.setProductId(RandomStringUtils.randomAlphanumeric(10));
        orderItem2.setName("Fast notebook");
        orderItem2.setQuantity(javaRandom.nextInt(50));
        // Preis gerundet auf 2 Nachkommastellen
        orderItem2.setPrice(BigDecimal.valueOf(javaRandom.nextDouble() * 100.00).
                setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
        orderItem2.setShortDesc("Work where you want.");
        orderItem2.setDescription("This notebook will help you complete your coding tasks in less time.");
        orderItem2.setType("Laptop");

        orderItems.add(orderItem2);

        order.setItems(orderItems);

        order.setTotalPrice(BigDecimal.valueOf(calculateTotal(order.getItems())).
                setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
        return order;
    }

    private static double calculateTotal(final List<OrderItem> items) {
        double total = 0.0;

        for (OrderItem item : items) {
            total = total + item.getPrice() * item.getQuantity();
        }

        return total;
    }

    /**
     * Generates a Test product as long as the product service is not ready.
     *
     * @return - a test product.
     */
    public static Product generateTestProduct() {
        Product product = new Product();
        product.setId(RandomStringUtils.randomAlphanumeric(10));
        Random javaRandom = new Random();
        int randomNumber = javaRandom.nextInt(1000);
        product.setName("Product Name " + randomNumber);
        product.setStock(javaRandom.nextInt(5000));
        // Preis gerundet auf 2 Nachkommastellen
        product.setPrice(BigDecimal.valueOf(javaRandom.nextDouble() * 100.00).
                setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
        product.setShortDesc("Short description " + randomNumber);
        product.setDescription("Long description " + randomNumber);
        product.setType("Type " + randomNumber);
        return product;
    }

    /**
     * Generates a test balance for the webshop.
     *
     * @return - a test balance to fill the frontend.
     */
    public static Balance generateTestBalance() {

        Balance balance = new Balance();

        List<Transaction> testTransactions = new ArrayList<>();
        Transaction testTransaction1 = new Transaction();
        testTransaction1.setCustomerId("customer1");
//        testTransaction1.setOrderId(1);
        testTransaction1.setRevenue(100.0);
        testTransactions.add(testTransaction1);
        Transaction testTransaction2 = new Transaction();
        testTransaction2.setCustomerId("customer2");
//        testTransaction2.setOrderId(2);
        testTransaction2.setRevenue(200.0);
        testTransactions.add(testTransaction2);

        balance.setTransactions(testTransactions);

        balance.setTotal(testTransactions.stream().mapToDouble(Transaction::getRevenue).sum());
        return balance;
    }
}
