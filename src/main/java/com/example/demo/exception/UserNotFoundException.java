package com.example.demo.exception;

public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException() {
        super("No existe un usuario con ese email");
    }
}
