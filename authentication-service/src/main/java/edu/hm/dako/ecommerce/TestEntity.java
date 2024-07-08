package edu.hm.dako.ecommerce;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/**
 * This is an example of how a database entity (which represents a database table) can be defined.
 * If you want to use database persistence, this entity needs to be modified to your needs.
 */
@Entity
public class TestEntity {

    private String id;
    private String name;

    @Id
    public String getId() {
        return id;
    }

    public void setId(final String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(final String name) {
        this.name = name;
    }
}
