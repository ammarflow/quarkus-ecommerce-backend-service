package edu.hm.dako.ecommerce.persistence;

/**
 * Publishing state of a basket event (outbox-like pattern).
 */
public enum PublishState {
    NEW, PUBLISHED, FAILED
}
