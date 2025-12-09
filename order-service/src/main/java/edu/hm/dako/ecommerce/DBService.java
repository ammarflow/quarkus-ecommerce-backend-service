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
 * Service for interacting with the in-memory relational database (H2) via JPA.
 */
@Transactional
@ApplicationScoped
public class DBService {
    private static final Logger LOGGER = Logger.getLogger(DBService.class.getName());

    @Inject
    private EntityManager em;

    /**
     * Persists a new order in the database.
     * Ensures bidirectional relationships between Order and OrderItems are set.
     *
     * @param order The order entity to save.
     */
    public void createOrder(final OrderEntity order) {
        if (order.getItems() != null) {
            // Set back-reference for items
            for (OrderItemEntity item : order.getItems()) {
                item.setOrder(order);
            }
        }
        em.persist(order);
        LOGGER.info("Created order with ID: " + order.getOrderId());
    }

    /**
     * Retrieves all orders belonging to a specific user.
     *
     * @param userId The UUID of the user.
     * @return A list of orders for the user.
     */
    public List<OrderEntity> findOrdersByUserId(final UUID userId) {
        TypedQuery<OrderEntity> query = em.createQuery(
                "SELECT o FROM OrderEntity o WHERE o.userId = :userId", OrderEntity.class);
        query.setParameter("userId", userId);
        return query.getResultList();
    }

    /**
     * Finds a specific order by its public logical UUID.
     *
     * @param orderId The public UUID of the order.
     * @return The OrderEntity if found, otherwise null.
     */
    public OrderEntity findOrderByOrderId(final UUID orderId) {
        TypedQuery<OrderEntity> query = em.createQuery(
                "SELECT o FROM OrderEntity o WHERE o.orderId = :orderId", OrderEntity.class);
        query.setParameter("orderId", orderId);
        return query.getResultStream().findFirst().orElse(null);
    }

    /**
     * Removes an order from the database.
     * Handles detached entities by merging them before removal.
     *
     * @param order The order entity to delete.
     */
    public void deleteOrder(final OrderEntity order) {
        OrderEntity managedOrder = order;
        if (!em.contains(order)) {
            managedOrder = em.merge(order);
        }
        em.remove(managedOrder);
        LOGGER.info("Deleted order: " + managedOrder.getOrderId());

    }
}