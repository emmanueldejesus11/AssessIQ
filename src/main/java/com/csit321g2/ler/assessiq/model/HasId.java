package com.csit321g2.ler.assessiq.model;

/** Implemented by every entity so references like {"quiz": {"id": 1}} can be resolved generically. */
public interface HasId {
    Long getId();
}
