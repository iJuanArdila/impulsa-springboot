package com.example.demo.entity;

// Los cuatro objetivos de marketing que propone RF04
public enum ObjetivoMarketing {
    AUMENTAR_CONSULTAS("Aumentar las consultas"),
    PROMOCIONAR_PRODUCTOS("Promocionar productos"),
    MEJORAR_INTERACCION("Mejorar la interacción"),
    INCREMENTAR_VENTAS("Incrementar las ventas");

    private final String descripcion;

    ObjetivoMarketing(String descripcion) {
        this.descripcion = descripcion;
    }

    public String getDescripcion() {
        return descripcion;
    }
}
