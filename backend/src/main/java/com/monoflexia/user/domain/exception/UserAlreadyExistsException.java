package com.monoflexia.user.domain.exception;

public class UserAlreadyExistsException extends RuntimeException {

    public UserAlreadyExistsException(String message) {
        super(message);
    }

    public static UserAlreadyExistsException withEmail(String email) {
        return new UserAlreadyExistsException("A user with email '" + email + "' already exists");
    }

    public static UserAlreadyExistsException withUsername(String username) {
        return new UserAlreadyExistsException("A user with username '" + username + "' already exists");
    }
}
