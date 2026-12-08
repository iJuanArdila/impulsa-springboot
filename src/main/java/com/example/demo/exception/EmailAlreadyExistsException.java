package com.example.demo.exception;

public class EmailAlreadyExistsException extends RuntimeException {

    public EmailAlreadyExistsException() {
        super("Ya existe un usuario con ese email");
    }
}
