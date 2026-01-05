package edu.hm.dako.ecommerce.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * This service interacts with the in-memory H2 database and provides
 * basic persistence operations for baskets and basket items.
 */
@ApplicationScoped
public class DBService {

    @Inject
    private EntityManager em;

    /**
     * Persists the given basket in the database.
     *
     * @param basket BasketEntity to persist
     */
    @Transactional
    public void createBasket(final BasketEntity basket) {
        em.persist(basket);
    }

    /**
     * Retrieves a BasketEntity by its UUID primary key.
     *
     * @param basketId UUID of the basket
     * @return the stored BasketEntity or null if not found
     */
    public BasketEntity getBasket(final UUID basketId) {
        if (basketId == null) {
            return null;
        }
        return em.find(BasketEntity.class, basketId);
    }

    /**
     * Finds baskets by publish state (e.g. {@link PublishState#NEW}) and limits the result size.
     * Uses a pessimistic write lock to reduce the risk of double-publishing when multiple instances run.
     *
     * @param state publish state to filter for (must not be {@code null})
     * @param limit maximum number of baskets to return (values &lt;= 0 are treated as 1)
     * @return list of baskets matching the given state, ordered by basketId (never {@code null})
     * @throws IllegalArgumentException if {@code state} is {@code null}
     */
    @Transactional
    public List<BasketEntity> findBasketsByPublishState(final PublishState state, final int limit) {
        if (state == null) {
            throw new IllegalArgumentException("state must not be null");
        }

        final int cappedLimit = Math.max(1, limit);

        final TypedQuery<BasketEntity> q = em.createQuery(
                "SELECT b FROM BasketEntity b WHERE b.publishState = :state ORDER BY b.basketId",
                BasketEntity.class
        );

        q.setParameter("state", state);
        q.setMaxResults(cappedLimit);
        q.setLockMode(LockModeType.PESSIMISTIC_WRITE);

        return q.getResultList();
    }
}