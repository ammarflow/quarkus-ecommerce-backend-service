package edu.hm.dako.ecommerce;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import java.util.UUID;


/**
 * This service interacts with the in-memory H2 database and provides
 * basic persistence operations for baskets and basket items.
 */
@Transactional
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
     * Stores the given basket in the database.
     *
     * @param basket BasketEntity to persist
     * @return the persisted BasketEntity
     */
    public BasketEntity createBasket(final BasketEntity basket) {
        em.persist(basket);
        return basket;
    }

    /**
     * Loads a BasketEntity from the database using the basketId (UUID).
     *
     * @param basketId UUID of the basket
     * @return the stored BasketEntity or null if not found
     */
    public BasketEntity getBasketByBasketId(final UUID basketId) {
        return em.find(BasketEntity.class, basketId);
    }
}