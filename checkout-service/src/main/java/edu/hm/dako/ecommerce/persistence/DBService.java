package edu.hm.dako.ecommerce.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.util.UUID;


/**
 * This service interacts with the in-memory H2 database and provides
 * basic persistence operations for baskets and basket items.
 */
@ApplicationScoped
public class DBService {

    /**
     * The EntityManager is an interface defined by the Java Persistence API (JPA)
     * specification to interact with relational database. In our case it is used
     * to interact with the H2 in-memory database.
     */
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
}