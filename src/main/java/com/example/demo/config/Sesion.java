package com.example.demo.config;

/**
 * La API no emite tokens: después del login, el frontend envía en cada petición el id del usuario
 * en este encabezado y los servicios solo devuelven los negocios (y sus datos) de ese usuario.
 * No reemplaza una autenticación real con Spring Security y JWT, que es la siguiente mejora.
 */
public final class Sesion {

    public static final String USUARIO = "X-Usuario-Id";

    private Sesion() {
    }
}
