package edu.hm.dako.ecommerce;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class DBService {

    @Inject
    EntityManager em;

    @Transactional
    public void createEntity(String entityDescription) {
        TestEntity gift = new TestEntity();
        gift.setName(entityDescription);
        em.persist(gift);
    }
}
