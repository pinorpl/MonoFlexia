package com.monoflexia.dynamic.domain.exception;

import java.util.UUID;

public class EntityNotFoundException extends RuntimeException {

    public EntityNotFoundException(String message) {
        super(message);
    }

    public static EntityNotFoundException byId(UUID id) {
        return new EntityNotFoundException("Entity definition not found with id: " + id);
    }

    public static EntityNotFoundException byName(String name) {
        return new EntityNotFoundException("Entity definition not found with name: " + name);
    }

    public static EntityNotFoundException recordById(UUID id) {
        return new EntityNotFoundException("Dynamic record not found with id: " + id);
    }
}
