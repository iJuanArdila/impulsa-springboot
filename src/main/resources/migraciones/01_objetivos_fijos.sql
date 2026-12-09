-- RF04: el objetivo de una publicación pasa de texto libre a uno de los 4 objetivos fijos.
-- Solo hace falta en bases creadas antes de este cambio; schema.sql ya crea la columna como ENUM.
USE impulsa;

-- 1. Convertir los textos que ya existen al objetivo más parecido
UPDATE publicacion SET objetivo = CASE
    WHEN LOWER(objetivo) LIKE '%vent%' OR LOWER(objetivo) LIKE '%vend%' OR LOWER(objetivo) LIKE '%compr%' THEN 'INCREMENTAR_VENTAS'
    WHEN LOWER(objetivo) LIKE '%consult%' OR LOWER(objetivo) LIKE '%mensaj%' OR LOWER(objetivo) LIKE '%pregunt%' THEN 'AUMENTAR_CONSULTAS'
    WHEN LOWER(objetivo) LIKE '%promo%' OR LOWER(objetivo) LIKE '%product%' OR LOWER(objetivo) LIKE '%conocer%' THEN 'PROMOCIONAR_PRODUCTOS'
    ELSE 'MEJORAR_INTERACCION'
END
WHERE objetivo NOT IN ('AUMENTAR_CONSULTAS', 'PROMOCIONAR_PRODUCTOS', 'MEJORAR_INTERACCION', 'INCREMENTAR_VENTAS');

-- 2. Restringir la columna a los 4 valores
ALTER TABLE publicacion
    MODIFY objetivo ENUM('AUMENTAR_CONSULTAS','PROMOCIONAR_PRODUCTOS','MEJORAR_INTERACCION','INCREMENTAR_VENTAS') NOT NULL;
