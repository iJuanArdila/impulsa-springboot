CREATE DATABASE impulsa;
USE impulsa;

CREATE TABLE usuario (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL
);

CREATE TABLE negocio (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL,
    categoria VARCHAR(255) NOT NULL,
    descripcion VARCHAR(1000),
    datos_contacto VARCHAR(255),
    usuario_id BIGINT NOT NULL,
    CONSTRAINT fk_negocio_usuario FOREIGN KEY (usuario_id) REFERENCES usuario(id)
);

CREATE TABLE producto (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(255) NOT NULL,
    descripcion VARCHAR(1000),
    negocio_id BIGINT NOT NULL,
    CONSTRAINT fk_producto_negocio FOREIGN KEY (negocio_id) REFERENCES negocio(id)
);

CREATE TABLE publicacion (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fecha_prevista DATE NOT NULL,
    formato VARCHAR(255) NOT NULL,
    objetivo ENUM('AUMENTAR_CONSULTAS','PROMOCIONAR_PRODUCTOS','MEJORAR_INTERACCION','INCREMENTAR_VENTAS') NOT NULL,
    estado ENUM('BORRADOR','PROGRAMADA','PUBLICADA') NOT NULL,
    negocio_id BIGINT NOT NULL,
    CONSTRAINT fk_publicacion_negocio FOREIGN KEY (negocio_id) REFERENCES negocio(id)
);

CREATE TABLE metrica (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    alcance INT NOT NULL CHECK (alcance >= 0),
    interacciones INT NOT NULL CHECK (interacciones >= 0),
    mensajes_recibidos INT NOT NULL CHECK (mensajes_recibidos >= 0),
    ventas INT NOT NULL CHECK (ventas >= 0),
    publicacion_id BIGINT NOT NULL,
    CONSTRAINT fk_metrica_publicacion FOREIGN KEY (publicacion_id) REFERENCES publicacion(id)
);
