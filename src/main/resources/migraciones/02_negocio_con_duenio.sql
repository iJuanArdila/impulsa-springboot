-- Cada negocio pasa a tener dueño (usuario_id): cada usuario solo ve sus propios negocios.
-- Solo hace falta en bases creadas antes de este cambio; schema.sql ya crea la columna.
USE impulsa;

-- 1. Columna opcional mientras se asignan los dueños
ALTER TABLE negocio ADD COLUMN usuario_id BIGINT NULL;

-- 2. Los negocios que ya existían quedan a nombre del primer usuario registrado
UPDATE negocio SET usuario_id = (SELECT MIN(id) FROM usuario) WHERE usuario_id IS NULL;

-- 3. Ahora sí, obligatoria y con llave foránea
ALTER TABLE negocio
    MODIFY usuario_id BIGINT NOT NULL,
    ADD CONSTRAINT fk_negocio_usuario FOREIGN KEY (usuario_id) REFERENCES usuario(id);
