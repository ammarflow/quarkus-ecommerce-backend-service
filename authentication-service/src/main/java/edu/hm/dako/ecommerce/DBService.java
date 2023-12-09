package edu.hm.dako.ecommerce;

import io.quarkus.runtime.Startup;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.transaction.Transactional;

import java.util.List;

@ApplicationScoped
public class DBService {

    @Inject
    EntityManager em;

    @Transactional
    @Startup
    void init() {
        // This method is called once when the application starts and can be used to generate
        // Default Entities like default users
        this.createEntity("entityid", "testentity");
    }

    public TestEntity createEntity(final String id, final String entityDescription) {
        TestEntity gift = new TestEntity();
        gift.setId(id);
        gift.setName(entityDescription);
        em.persist(gift);
        return gift;
    }

    public TestEntity createEntity(final String entityDescription) {
        TestEntity gift = new TestEntity();
        gift.setName(entityDescription);
        em.persist(gift);
        return gift;
    }

    public TestEntity getEntity(final String id) {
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
