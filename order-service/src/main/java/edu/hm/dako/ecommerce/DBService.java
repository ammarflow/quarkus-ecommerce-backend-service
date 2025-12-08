package edu.hm.dako.ecommerce;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * This service can be used to interact with an in-memory relational database called H2.
 */
@Transactional
@ApplicationScoped
public class DBService {
    private static final Logger LOGGER = Logger.getLogger(DBService.class.getName());

    @Inject
    private EntityManager em;

    /**
     * Speichert eine neue Order in der Datenbank.
     * Wird vom KafkaMessageConsumer genutzt.
     */
    public void createOrder(OrderEntity order) {
        if (order.getItems() != null) { // Rückverweis
            for (OrderItemEntity item : order.getItems()) {
                item.setOrder(order);
            }
        }
        em.persist(order);
        LOGGER.info("Created order with ID: " + order.getOrderId());
    }

    /**
     * Findet alle Bestellungen eines bestimmten Users.
     * Wird vom OrderService (getOrders) aufgerufen.
     */
    public List<OrderEntity> findOrdersByUserId(UUID userId) {
        TypedQuery<OrderEntity> query = em.createQuery(
                "SELECT o FROM OrderEntity o WHERE o.userId = :userId", OrderEntity.class);
        query.setParameter("userId", userId);
        return query.getResultList();
    }

    /**
     * Findet eine einzelne Order anhand der UUID.
     * Wird vom OrderService (cancelOrder) aufgerufen.
     */
    public OrderEntity findOrderByOrderId(UUID orderId) {
        TypedQuery<OrderEntity> query = em.createQuery(
                "SELECT o FROM OrderEntity o WHERE o.orderId = :orderId", OrderEntity.class);
        query.setParameter("orderId", orderId);
        return query.getResultStream().findFirst().orElse(null);    }

    /**
     * Löscht eine Order aus der Datenbank.
     * Wird vom OrderService (cancelOrder) aufgerufen.
     */
    public void deleteOrder(OrderEntity order) {
        if (order != null) {
            if (!em.contains(order)) {
                order = em.merge(order);
            }
            em.remove(order);
            LOGGER.info("Deleted order: " + order.getOrderId());
        }
    }
}