package edu.hm.dako.ecommerce;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;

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
