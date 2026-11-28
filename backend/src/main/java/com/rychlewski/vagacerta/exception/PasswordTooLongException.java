package com.rychlewski.vagacerta.exception;

public class PasswordTooLongException extends RuntimeException {
    public PasswordTooLongException(String message) {
        super(message);
    }
}
