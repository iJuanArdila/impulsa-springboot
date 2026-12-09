package com.example.demo.exception;

public class PeriodoInvalidoException extends RuntimeException {

    public PeriodoInvalidoException() {
        super("La fecha 'desde' no puede ser posterior a 'hasta'");
    }
}
