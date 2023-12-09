package edu.hm.dako.ecommerce;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;

import java.util.List;

@ApplicationScoped
public class DBService {

    @Inject
    EntityManager em;

    public TestEntity createEntity(final String entityDescription) {
        TestEntity gift = new TestEntity();
        gift.setName(entityDescription);
        em.persist(gift);
        return gift;
    }

    public TestEntity getEntity(final Long id) {
        return em.find(TestEntity.class, id);
    }

    public void removeEntity(final TestEntity entity) {
        em.remove(entity);
    }

    public List<TestEntity> getAllEntitiesFromDB() {
        Query query = em.createQuery("select t from " + TestEntity.class.getName() + " t", TestEntity.class);
        return query.getResultList();
    }

}
