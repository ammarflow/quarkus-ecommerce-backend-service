package edu.hm.dako.ecommerce;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * This service handles all direct interactions with the database (H2/PostgreSQL).
 * It abstracts the EntityManager and provides specific query methods for Products and Reservations.
 */
@Transactional
@ApplicationScoped
public class DBService {

    /**
     * The EntityManager is an interface defined by the Java Persistence API (JPA)
     * specification to interact with relational database.
     */
    @Inject
    private EntityManager em;

    /**
     * Persists a given entity (Product or Reservation) to the database.
     *
     * @param entity - the entity object to be saved
     */
    public void persist(final Object entity) {
        em.persist(entity);
    }

    /**
     * Removes a given entity from the database.
     *
     * @param entity - the entity object to be deleted
     */
    public void remove(final Object entity) {
        em.remove(entity);
    }

    /**
     * Fetches a ProductEntity by its UUID.
     *
     * @param id - the UUID of the product
     * @return ProductEntity found for the given id, or null if not found
     */
    public ProductEntity findProduct(final UUID id) {
        return em.find(ProductEntity.class, id.toString());
    }

    /**
     * Fetches a ProductEntity by its UUID and locks the database row for writing (Pessimistic Write).
     * This prevents Dirty Reads and Lost Updates during stock reservation.
     * A timeout is set to avoid infinite blocking.
     *
     * @param id - the UUID of the product
     * @return ProductEntity found for the given id, or null if not found
     */
    public ProductEntity getProductEntityWithLockAndTimeout(final UUID id) {
        if (id == null) {
            return null;
        }

        Map<String, Object> properties = new HashMap<>();

        properties.put("javax.persistence.lock.timeout", 7000L);

        return em.find(ProductEntity.class, id.toString(), LockModeType.PESSIMISTIC_WRITE, properties);
    }

    /**
     * Fetches all Product entities from the database.
     *
     * @return a List containing all products from the database
     */
    public List<ProductEntity> getAllProducts() {
        TypedQuery<ProductEntity> query = em.createQuery("SELECT p FROM ProductEntity p", ProductEntity.class);

        return query.getResultList();
    }

    /**
     * Fetches a ReservationEntity by its UUID.
     *
     * @param id - the UUID of the reservation
     * @return ReservationEntity found for the given id, or null if not found
     */
    public ReservationEntity findReservation(final UUID id) {
        if (id == null) {
            return null;
        }

        return em.find(ReservationEntity.class, id.toString());
    }

    /**
     * Fetches all Reservation entities from the database.
     * Required for the background scheduler to find and prune expired reservations.
     *
     * @return a List containing all reservations
     */
    public List<ReservationEntity> getAllReservations() {
        TypedQuery<ReservationEntity> query = em.createQuery("SELECT r FROM ReservationEntity r", ReservationEntity.class);

        return query.getResultList();
    }

    public List<ReservationEntity> getPendingReservations() {
        return em.createQuery("SELECT r FROM ReservationEntity r WHERE r.status = 'PENDING'", ReservationEntity.class).getResultList();
    }

}