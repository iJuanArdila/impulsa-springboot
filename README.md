# Impulsa

API REST en Spring Boot para que pequeños negocios planeen sus publicaciones en redes sociales y registren sus métricas de rendimiento. Incluye registro y login con contraseña hasheada, documentación con Swagger, una colección de Postman y un frontend básico.

**Autores:** Juan Ardila y Brayan Castañeda

## Tecnologías

- Java 17, Spring Boot 4.1, Maven
- Spring Data JPA (Hibernate) + MySQL/MariaDB (driver de MariaDB)
- Bean Validation (jakarta), Lombok
- springdoc-openapi 3 (Swagger UI)
- spring-security-crypto (BCrypt)
- H2 en memoria solo para los tests

## Arquitectura en capas

```
Cliente (frontend / Postman / Swagger)
        │  JSON + HTTP
        ▼
controller   → recibe la petición, valida con @Valid, responde con el código HTTP
        │  DTO (records)
        ▼
service      → lógica de negocio, convierte DTO ↔ entidad, hashea contraseñas
        │  entidad
        ▼
repository   → JpaRepository (patrón Repository), Spring genera el SQL
        │
        ▼
Base de datos (negocio, producto, publicacion, metrica, usuario)
```

| Paquete | Contenido |
|---|---|
| `entity` | Tablas mapeadas con JPA (`@Entity`, `@ManyToOne`) |
| `repository` | Interfaces `JpaRepository` |
| `service` | Lógica de negocio y mapeo DTO ↔ entidad |
| `controller` | Endpoints REST documentados con Swagger |
| `dto` | Records de entrada (con validaciones) y de salida |
| `exception` | Excepciones propias + `GlobalExceptionHandler` |
| `config` | `PasswordEncoder` (SHA-256 + BCrypt) y datos de OpenAPI |
| `jdbc` | Ejercicio del patrón Repository con JDBC puro (guía de clase) |

Relaciones: `Negocio 1──< Producto`, `Negocio 1──< Publicacion 1──< Metrica`.

## Cómo ejecutarlo

1. Encender MySQL/MariaDB y ejecutar `src/main/resources/schema.sql` (crea la BD `impulsa` y sus tablas).
2. Copiar `.env.example` como `.env` y poner las credenciales de la base de datos.
3. Ejecutar:

   ```bash
   ./mvnw spring-boot:run
   ```

4. Abrir:
   - Frontend: http://localhost:8080
   - Swagger UI: http://localhost:8080/swagger-ui.html
   - OpenAPI (JSON): http://localhost:8080/v3/api-docs

Tests (usan H2, no necesitan la base de datos real): `./mvnw test`

## Endpoints

Base: `/api/v1`

| Recurso | Rutas |
|---|---|
| Usuarios | `POST /usuarios` (registro), `POST /usuarios/login`, `GET /usuarios`, `GET /usuarios/{id}` |
| Negocios | `GET`, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}` en `/negocios` |
| Productos | igual en `/productos` (requiere `negocioId`) |
| Publicaciones | igual en `/publicaciones` (requiere `negocioId`; estado `BORRADOR`, `PROGRAMADA` o `PUBLICADA`) |
| Métricas | igual en `/metricas` (requiere `publicacionId`) |

Códigos de respuesta: `200` OK, `201` creado, `204` eliminado, `400` datos inválidos, `401` contraseña incorrecta, `404` no existe, `409` email repetido o registro con dependientes.

## Contraseñas

Las contraseñas nunca se guardan en texto plano:

```
contraseña → SHA-256 → Base64 (44 caracteres) → BCrypt (sal + costo 10) → hash de 60 caracteres en la BD
```

- **BCrypt** es lento a propósito y trae la sal incluida en el propio hash (`$2a$10$` + 22 caracteres de sal + 31 caracteres de hash).
- **El pre-hash SHA-256** evita el límite de 72 bytes de BCrypt: sin él, dos contraseñas largas que solo se diferencian después del byte 72 darían el mismo hash.
- **En el login** no se "desencripta" nada: se vuelve a hashear la contraseña recibida y se compara con `passwordEncoder.matches()`.

## Postman

Importar `postman/Impulsa.postman_collection.json`. La colección tiene 35 peticiones en orden (usuarios → negocios → productos → publicaciones → métricas → eliminación) y se puede correr completa con el *Collection Runner*: cada petición guarda en variables los ids que usan las siguientes. Incluye los casos de error (400, 401, 404 y 409).

## Frontend

HTML, CSS y JavaScript puro en `src/main/resources/static/`, servidos por el mismo Spring Boot (por eso no hace falta CORS). Tiene pantallas de registro y login, y CRUD de negocios, productos, publicaciones y métricas con listas desplegables para las llaves foráneas.
