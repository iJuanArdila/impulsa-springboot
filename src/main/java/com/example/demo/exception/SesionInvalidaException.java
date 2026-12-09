package com.example.demo.exception;

public class SesionInvalidaException extends RuntimeException {

    public SesionInvalidaException() {
        super("Inicia sesión: el usuario indicado en X-Usuario-Id no existe");
    }
}
