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
        order.setOrderId(javaRandom.nextInt());
        order.setUserId(javaRandom.nextInt());

        List<OrderItem> orderItems = new ArrayList<>();

        OrderItem orderItem1 = new OrderItem();
        orderItem1.setProductId(RandomStringUtils.randomAlphanumeric(10));
        orderItem1.setName("shoes");
        orderItem1.setQuantity(javaRandom.nextInt(50));
        // Preis gerundet auf 2 Nachkommastellen
        orderItem1.setPrice(BigDecimal.valueOf(javaRandom.nextDouble() * 100.00).
                setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
        orderItem1.setShortDesc("ABC");
        orderItem1.setDescription("ABC DEF GHI ...");

        orderItems.add(orderItem1);

        OrderItem orderItem2 = new OrderItem();
        orderItem2.setProductId(RandomStringUtils.randomAlphanumeric(10));
        orderItem2.setName("bags");
        orderItem2.setQuantity(javaRandom.nextInt(50));
        // Preis gerundet auf 2 Nachkommastellen
        orderItem2.setPrice(BigDecimal.valueOf(javaRandom.nextDouble() * 100.00).
                setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
        orderItem2.setShortDesc("Nulla facilisi.");
        orderItem2.setDescription("Cras sagittis. Praesent nec nisl a purus blandit viverra. ");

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
        product.setName("Product Name " + javaRandom.nextInt());
        product.setStock(javaRandom.nextInt(5000));
        // Preis gerundet auf 2 Nachkommastellen
        product.setPrice(BigDecimal.valueOf(javaRandom.nextDouble() * 100.00).
                setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
        product.setShortDesc("Nulla facilisi.");
        product.setDescription("Cras sagittis. Praesent nec nisl a purus blandit viverra. ");
        return product;
    }

}
