package edu.hm.dako.ecommerce;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;

/**
 * This is an example of how a database entity (which represents a database table) can be defined.
 * If you want to use database persistence, this entity needs to be modified to your needs.
 */
@Entity
public class TestEntity {

    private Long id;
    private String name;

    @Id
    @SequenceGenerator(name = "testSeq", sequenceName = "test_id_seq", allocationSize = 1, initialValue = 1)
    @GeneratedValue(generator = "testSeq")
    public Long getId() {
        return id;
    }

    public void setId(final Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(final String name) {
        this.name = name;
    }
}
