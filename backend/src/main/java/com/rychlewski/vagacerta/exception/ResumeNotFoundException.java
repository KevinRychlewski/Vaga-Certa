package com.rychlewski.vagacerta.exception;

public class ResumeNotFoundException extends RuntimeException {
    public ResumeNotFoundException() {
        super("Você ainda não enviou um currículo.");
    }
}
