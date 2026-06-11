package com.monoflexia.dynamic.domain.exception;

public class InvalidPropertyException extends RuntimeException {

    public InvalidPropertyException(String message) {
        super(message);
    }

    public static InvalidPropertyException missingRequired(String attributeName) {
        return new InvalidPropertyException("Required property '" + attributeName + "' is missing");
    }

    public static InvalidPropertyException invalidType(String attributeName, String expectedType) {
        return new InvalidPropertyException(
                "Property '" + attributeName + "' must be of type " + expectedType);
    }

    /** Thrown when a property key is not declared in the entity's AttributeDefinition (M4). */
    public static InvalidPropertyException undeclaredField(String attributeName) {
        return new InvalidPropertyException(
                "Property '" + attributeName + "' is not declared in the entity schema");
    }
}
