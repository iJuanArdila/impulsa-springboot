# Impulsa

API REST en Spring Boot para que pequeños negocios planeen sus publicaciones en redes sociales y registren las métricas de cada una. Incluye registro y login con contraseña hasheada, documentación con Swagger, una colección de Postman y un frontend básico.

**Autores:** Juan Ardila y Brayan Castañeda

## Contenido

1. [Tecnologías](#1-tecnologías)
2. [Cómo ejecutarlo](#2-cómo-ejecutarlo)
3. [Arquitectura en capas](#3-arquitectura-en-capas)
4. [Base de datos](#4-base-de-datos)
5. [Componentes por capa](#5-componentes-por-capa)
6. [Registro, login y contraseñas](#6-registro-login-y-contraseñas)
7. [Análisis y recomendaciones](#7-análisis-y-recomendaciones)
8. [Ideas de contenido](#8-ideas-de-contenido)
9. [Swagger](#9-swagger)
10. [Postman](#10-postman)
11. [Frontend](#11-frontend)
12. [Decisiones de diseño y preguntas frecuentes](#12-decisiones-de-diseño-y-preguntas-frecuentes)

---

## 1. Tecnologías

| Tecnología | Para qué se usa |
|---|---|
| Java 17 + Spring Boot 4.1 + Maven | Base del backend |
| Spring Data JPA (Hibernate) | Mapeo de entidades a tablas y repositorios sin SQL |
| MySQL 8 / MariaDB + driver `org.mariadb.jdbc.Driver` | Base de datos real |
| Bean Validation (jakarta) | Validación de los DTOs de entrada (`@NotBlank`, `@Email`…) |
| Lombok | Getters, setters y constructores generados |
| springdoc-openapi 3 | Swagger UI y especificación OpenAPI |
| spring-security-crypto | `PasswordEncoder` con BCrypt |
| H2 (solo tests) | Base de datos en memoria para que los tests no dependan de MySQL |

## 2. Cómo ejecutarlo

1. Encender MySQL/MariaDB y ejecutar **una sola vez** `src/main/resources/schema.sql` (crea la base de datos `impulsa` y sus tablas).
2. Copiar `.env.example` como `.env` en la raíz del proyecto y poner las credenciales. El `.env` no se sube a git.
3. Ejecutar:

   ```bash
   ./mvnw spring-boot:run
   ```

4. Abrir:
   - Frontend: http://localhost:8080
   - Swagger UI: http://localhost:8080/swagger-ui.html
   - OpenAPI (JSON): http://localhost:8080/v3/api-docs

Tests: `./mvnw test` (usan H2 en memoria y levantan el servidor real en un puerto libre).

## 3. Arquitectura en capas

Cada capa tiene una sola responsabilidad y solo habla con la capa de al lado:

```
Cliente (frontend / Postman / Swagger)
        │  JSON + HTTP
        ▼
CONTROLLER   → recibe la petición, valida el JSON (@Valid) y responde con el código HTTP
        │  DTO
        ▼
SERVICE      → lógica de negocio; convierte DTO ↔ entidad; hashea contraseñas
        │  entidad
        ▼
REPOSITORY   → habla con la base de datos (patrón Repository con JpaRepository)
        │  SQL (lo genera Hibernate)
        ▼
BASE DE DATOS (negocio, producto, publicacion, metrica, usuario)
```

| Paquete | Contenido |
|---|---|
| `entity` | Clases que representan tablas (`@Entity`) |
| `repository` | Interfaces que extienden `JpaRepository` |
| `service` | Lógica de negocio y mapeo entre DTO y entidad |
| `controller` | Endpoints REST documentados con Swagger |
| `dto` | Records de entrada (con validaciones) y de salida |
| `exception` | Excepciones propias y `GlobalExceptionHandler` |
| `config` | `PasswordEncoder` (SHA-256 + BCrypt) e información de OpenAPI |
| `jdbc` | Ejercicio de la guía del patrón Repository con JDBC puro (`DatabaseConfig`, `UserRepository`, `UserService`, `UserValidator`) |

### Ejemplo del recorrido de una petición

`POST /api/v1/productos` con `{ "nombre": "Latte", "descripcion": "Con leche", "negocioId": 1 }`:

1. `ProductoController` recibe el JSON y lo convierte en un `ProductoRequestDTO`. Gracias a `@Valid` se revisan las reglas (`@NotBlank`, `@NotNull`); si algo falla, el `GlobalExceptionHandler` responde **400** y nunca se llega al service.
2. El controller llama a `ProductoService.crear(dto)`.
3. El service busca el negocio con id 1 en `NegocioRepository`. Si no existe, lanza `ResourceNotFoundException` y la API responde **404**. Si existe, crea la entidad `Producto`, le copia los datos del DTO y le asigna el negocio.
4. `ProductoRepository.save(producto)` hace el `INSERT`.
5. El service convierte la entidad guardada en un `ProductoResponseDTO`.
6. El controller la devuelve con **201 Created**.

### Por qué separar en capas

- Cada clase hace una sola cosa (principio de responsabilidad única): el controller no sabe de SQL y el repository no sabe de HTTP.
- Se puede cambiar una capa (por ejemplo, de H2 a MySQL) sin tocar las demás.
- Es más fácil de probar, de leer y de repartir entre el equipo.

## 4. Base de datos

El esquema se crea a mano con `schema.sql`; Hibernate no modifica las tablas (`spring.jpa.hibernate.ddl-auto=none`).

```
usuario 1 ──< negocio 1 ──< producto
              negocio 1 ──< publicacion 1 ──< metrica
```

- **Llaves foráneas con nombre** (`fk_negocio_usuario`, `fk_producto_negocio`, `fk_publicacion_negocio`, `fk_metrica_publicacion`): no puede existir un negocio sin dueño ni un producto sin negocio, ni borrarse un negocio que todavía tenga productos o publicaciones (la API responde **409**).
- **`CHECK (... >= 0)`** en las métricas: la base de datos rechaza valores negativos aunque alguien se salte la API.
- **`ENUM('BORRADOR','PROGRAMADA','PUBLICADA')`** en el estado de la publicación y **`ENUM`** con los 4 objetivos de marketing en su objetivo (RF04).
- **Migraciones:** `schema.sql` crea la base desde cero. Si la base se creó antes de un cambio, se aplica el script correspondiente de `src/main/resources/migraciones/` (por ejemplo, `01_objetivos_fijos.sql` convierte los objetivos de texto libre al objetivo más parecido y `02_negocio_con_duenio.sql` asigna los negocios existentes al primer usuario registrado).
- **`email UNIQUE`** en usuario.
- **Columnas en snake_case** (`datos_contacto`, `negocio_id`): es la convención con la que Hibernate convierte los atributos camelCase (`datosContacto`), así que no hace falta `@Column(name = ...)`.

### Configuración (`application.properties`)

```properties
spring.config.import=optional:file:.env[.properties]
spring.datasource.url=${DB_URL:jdbc:mariadb://localhost:3306/impulsa?allowPublicKeyRetrieval=true}
spring.datasource.driver-class-name=org.mariadb.jdbc.Driver
spring.datasource.username=${DB_USER:root}
spring.datasource.password=${DB_PASSWORD}
spring.jpa.hibernate.ddl-auto=none
spring.jpa.show-sql=true
spring.jpa.database-platform=org.hibernate.dialect.MySQLDialect
```

- Las credenciales salen del `.env`, que no se sube a git.
- El servidor usado es **MySQL 8**, pero se conecta con el **driver de MariaDB** que pide la guía. Es compatible porque MariaDB y MySQL comparten el protocolo. El dialecto se fija a mano (`MySQLDialect`) para que Hibernate no lo adivine mal.
- `allowPublicKeyRetrieval=true` evita el error *"RSA public key is not available client side"*. MySQL 8 usa `caching_sha2_password`: mientras la contraseña está en su caché la conexión funciona, pero después de reiniciar MySQL el driver necesita pedir la clave pública del servidor para enviarla cifrada. En `localhost` es seguro.

## 5. Componentes por capa

### 5.1 Entidades (`entity`)

Una entidad es una clase Java que representa una tabla: cada objeto es una fila y cada atributo es una columna.

| Anotación | Significado |
|---|---|
| `@Entity` / `@Table(name = "producto")` | La clase es una tabla y este es su nombre |
| `@Id` + `@GeneratedValue(strategy = IDENTITY)` | Llave primaria autoincremental |
| `@Column(nullable = false)` | Columna obligatoria (`NOT NULL`) |
| `@Enumerated(EnumType.STRING)` | Guarda el enum como texto (`"BORRADOR"`, `"INCREMENTAR_VENTAS"`), no como número; es legible y no se rompe si se reordena el enum |
| `@ManyToOne(fetch = LAZY, optional = false)` + `@JoinColumn(name = "negocio_id")` | Muchos productos pertenecen a un negocio; crea la llave foránea `negocio_id` |

`FetchType.LAZY` hace que el negocio solo se cargue de la base de datos cuando realmente se usa. Lombok (`@Getter`, `@Setter`, `@NoArgsConstructor`) genera el código repetitivo; JPA exige el constructor vacío.

`Metrica` tiene `@ManyToOne` hacia `Publicacion`: una publicación puede tener varias mediciones en el tiempo.

### 5.2 Repositorios (`repository`) – patrón Repository

Son interfaces, no clases:

```java
public interface ProductoRepository extends JpaRepository<Producto, Long> { }
```

Spring Data genera la implementación al arrancar la aplicación. Métodos incluidos:

| Método | SQL equivalente |
|---|---|
| `findAll()` | `SELECT * FROM producto` |
| `findById(id)` | `SELECT ... WHERE id = ?` (devuelve `Optional`) |
| `save(entidad)` | `INSERT` si es nueva, `UPDATE` si ya existe |
| `deleteById(id)` | `DELETE ... WHERE id = ?` |
| `existsById(id)` | `true` / `false` |

También se pueden declarar consultas por nombre (*query methods*), como `Optional<Usuario> findByEmail(String email)` en `UsuarioRepository`.

El paquete `jdbc` contiene la versión "a mano" del mismo patrón, con `DriverManager`, `Connection` y SQL escrito, tal como en la guía de clase. Sirve para comparar: `JpaRepository` reemplaza todo ese código.

### 5.3 Servicios (`service`)

`@Service` marca dónde vive la lógica de negocio. Cada service:

1. Orquesta el CRUD: `listar`, `buscarPorId`, `crear`, `actualizar`, `eliminar`.
2. Verifica las relaciones: al crear un producto busca el negocio y lanza `ResourceNotFoundException` si no existe.
3. Convierte entre DTO y entidad con dos métodos privados, `aplicar(entidad, dto)` y `toResponse(entidad)`, que se reutilizan en `crear` y `actualizar`.

| Concepto | Para qué |
|---|---|
| `@RequiredArgsConstructor` | Inyección de dependencias por constructor: Spring entrega el repository ya creado, sin `new`. Las dependencias quedan `final`, son obligatorias y es fácil probarlas |
| `@Transactional` | O se guardan todos los cambios o ninguno (rollback si ocurre una excepción). `readOnly = true` en las consultas |
| `Optional` / `boolean` | Si `buscarPorId` o `actualizar` devuelven `Optional` vacío, la API responde 404; si `eliminar` devuelve `false`, también. El service no conoce HTTP: el controller decide el código de estado |

### 5.4 Controladores (`controller`)

`@RestController` + `@RequestMapping("/api/v1/...")`. El `v1` es la versión de la API: permite crear una `v2` sin romper a quienes usan la `v1`.

| Método | Ruta | Acción | Éxito | Errores |
|---|---|---|---|---|
| GET | `/api/v1/{recurso}` | Listar | 200 | |
| GET | `/api/v1/{recurso}/{id}` | Consultar uno | 200 | 404 |
| POST | `/api/v1/{recurso}` | Crear | 201 | 400, 404 (relación inexistente) |
| PUT | `/api/v1/{recurso}/{id}` | Actualizar | 200 | 400, 404 |
| DELETE | `/api/v1/{recurso}/{id}` | Eliminar | 204 | 404, 409 (tiene dependientes) |

Los recursos son `negocios`, `productos`, `publicaciones` y `metricas`. Usuarios tiene sus propias rutas (ver [sección 6](#6-registro-login-y-contraseñas)), igual que el análisis (ver [sección 7](#7-análisis-y-recomendaciones)) y las ideas de contenido (ver [sección 8](#8-ideas-de-contenido)).

`@PathVariable` toma el `{id}` de la URL, `@RequestBody` convierte el JSON en un DTO y `@Valid` activa las validaciones. `ResponseEntity<T>` permite elegir el código de estado. El controller es "delgado": solo traduce HTTP a llamadas al service.

### 5.5 DTOs (`dto`) – records de Java 17

Un record es una clase inmutable y compacta:

```java
public record ProductoResponseDTO(Long id, String nombre, String descripcion, Long negocioId) { }
```

Reemplaza los atributos, el constructor, los getters, `equals`, `hashCode` y `toString`. Los valores se leen con `dto.nombre()`.

Hay dos DTOs por entidad:

- **RequestDTO:** lo que envía el cliente, sin `id`. Lleva las validaciones (`@NotBlank`, `@NotNull`, `@PositiveOrZero`, `@Email`, `@Size`), cada una con su mensaje.
- **ResponseDTO:** lo que devuelve la API. `UsuarioResponseDTO` **no incluye la contraseña**.

Por qué usar DTOs en vez de devolver las entidades:

1. Evitan la recursividad infinita al convertir a JSON (negocio → productos → negocio…): se devuelve solo `negocioId`.
2. Seguridad: solo se expone lo que se decide, como la contraseña en el caso de los usuarios.
3. Desacoplan la API de las tablas.
4. Las validaciones de entrada no ensucian la entidad.
5. Evitan errores al convertir a JSON relaciones `LAZY` que todavía no se han cargado.

### 5.6 Manejo de errores (`exception`)

`@RestControllerAdvice` crea un interceptor global que atrapa las excepciones de cualquier controlador y las convierte en un JSON limpio:

| Excepción | Estado | Cuándo ocurre |
|---|---|---|
| `MethodArgumentNotValidException` | 400 | Falla `@Valid` en un DTO |
| `HttpMessageNotReadableException` | 400 | JSON mal formado, estado fuera del enum o fecha incorrecta |
| `ResourceNotFoundException` | 404 | `negocioId` / `publicacionId` no existe |
| `SolicitudInvalidaException` | 400 | Pedir ideas con un producto que no es del negocio |
| `MissingServletRequestParameterException` | 400 | Falta un parámetro obligatorio de la URL (por ejemplo, `objetivo`) |
| `UserNotFoundException` | 404 | Login con un email que no está registrado |
| `InvalidCredentialsException` | 401 | Login con contraseña incorrecta |
| `MissingRequestHeaderException` | 401 | Petición sin el encabezado `X-Usuario-Id` (sin sesión) |
| `SesionInvalidaException` | 401 | Crear un negocio con un `X-Usuario-Id` que no existe |
| `EmailAlreadyExistsException` | 409 | Registro con un email ya usado |
| `DataIntegrityViolationException` | 409 | Borrar algo que tiene dependientes |

Ejemplo: si se crea un producto sin nombre y sin negocio, la respuesta es

```json
{ "nombre": "El nombre es obligatorio", "negocioId": "El negocioId es obligatorio" }
```

## 6. Registro, login y contraseñas

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/api/v1/usuarios` | Registrar (201; 400 si los datos son inválidos; 409 si el email ya existe) |
| POST | `/api/v1/usuarios/login` | Iniciar sesión (200; 401 si la contraseña es incorrecta; 404 si el usuario no existe) |
| GET | `/api/v1/usuarios` | Listar usuarios (sin contraseña) |
| GET | `/api/v1/usuarios/{id}` | Consultar un usuario |

### Cada usuario solo ve sus negocios

Cada negocio tiene dueño (`negocio.usuario_id`). La API no emite tokens: después del login, el frontend envía en **todas** las peticiones el encabezado `X-Usuario-Id` con el id del usuario (la constante está en `config/Sesion`).

1. El controlador lee el encabezado con `@RequestHeader(Sesion.USUARIO) Long usuarioId` y se lo pasa al servicio.
2. El servicio consulta con métodos del repositorio que filtran por dueño, por ejemplo `findByIdAndUsuarioId` o, para productos, `findByIdAndNegocioUsuarioId` (Spring Data recorre `producto → negocio → usuario`).
3. Si el registro es de otro usuario, la consulta no lo encuentra y la API responde **404**, igual que si no existiera; así no revela qué ids usan los demás. También responde 404 si se intenta crear un producto o publicación en un negocio ajeno.
4. Sin el encabezado responde **401**.

`ApiHttpTest.cadaUsuarioSoloVeSusNegocios` lo comprueba con dos usuarios.

**Limitación:** el encabezado lo puede escribir cualquiera (por ejemplo, desde Postman), así que separa los datos de cada usuario en la aplicación, pero no es una autenticación real. El siguiente paso es Spring Security con JWT: el login devolvería un token firmado y el servidor sacaría el usuario de ese token en vez de confiar en el encabezado.

### Cómo se guarda la contraseña

```
contraseña → SHA-256 → Base64 (44 caracteres) → BCrypt (sal + costo) → hash de 60 caracteres en la BD
```

Lo implementa `config/Sha256BCryptPasswordEncoder`, registrado como el `PasswordEncoder` de la aplicación en `PasswordConfig`.

- **Hashing, no cifrado.** El cifrado es reversible si se tiene la clave; el hash no se puede revertir. En el login no se "desencripta" nada: se vuelve a hashear lo que escribió el usuario y se compara con `passwordEncoder.matches()`.
- **Por qué BCrypt y no SHA-256 solo.** SHA-256 es ultrarrápido (una GPU prueba miles de millones por segundo). BCrypt es lento a propósito, trae la sal incluida y su factor de costo se puede subir a medida que mejora el hardware.
- **Partes de un hash BCrypt:** `$2a$` (versión) + `10$` (costo: 2¹⁰ iteraciones) + 22 caracteres de sal + 31 caracteres de hash. La sal hace que dos usuarios con la misma contraseña tengan hashes distintos, lo que inutiliza las *rainbow tables*.
- **Por qué el pre-hash SHA-256.** BCrypt solo procesa los primeros 72 bytes y descarta el resto en silencio. Sin el pre-hash, dos contraseñas largas que solo difieren después del byte 72 darían el mismo hash. SHA-256 las reduce siempre a 32 bytes; la protección contra fuerza bruta la sigue dando BCrypt. Lo comprueba un test de `UsuarioServiceTest`.

## 7. Análisis y recomendaciones

Cubre los requisitos RF09 (estadísticas), RF10 (comparación), RF11 (recomendaciones) y RF12 (historial) de la propuesta. Tal como dice la propuesta, **no usa IA ni se conecta a las redes sociales**: aplica reglas predefinidas sobre las métricas ingresadas a mano. No necesita tablas nuevas; todo se calcula en `AnalisisService` a partir de las publicaciones y métricas guardadas.

| Método | Ruta | Requisito | Devuelve |
|---|---|---|---|
| GET | `/api/v1/publicaciones/{id}/analisis` | RF11 | Tasas, rendimiento y recomendaciones de una publicación |
| GET | `/api/v1/negocios/{id}/estadisticas?desde=&hasta=` | RF09 + RF11 | Totales y promedios del periodo, rendimiento por formato, mejor publicación y recomendaciones generales |
| GET | `/api/v1/negocios/{id}/comparacion?criterio=` | RF10 | Publicaciones con métricas ordenadas de mejor a peor |
| GET | `/api/v1/negocios/{id}/historial?desde=&hasta=` | RF12 | Todas las publicaciones del periodo, de la más reciente a la más antigua, con su análisis |

`desde` y `hasta` son opcionales (formato `yyyy-MM-dd`) y filtran por la fecha prevista de la publicación. Los criterios de comparación son `ALCANCE`, `INTERACCIONES`, `MENSAJES`, `VENTAS`, `TASA_INTERACCION` (por defecto) y `TASA_CONVERSION`. Un periodo con `desde` posterior a `hasta` o un criterio inexistente responden **400**; un negocio inexistente, **404**.

### Indicadores

Una publicación puede tener varias mediciones en el tiempo. Cada medición es un corte acumulado, así que se analiza **la más reciente** (la de mayor id).

| Indicador | Fórmula | Qué mide |
|---|---|---|
| Tasa de interacción | interacciones / alcance × 100 | Cuánto conecta el contenido con quien lo ve |
| Tasa de mensajes | mensajes / alcance × 100 | Cuántos se animan a escribir |
| Tasa de conversión | ventas / mensajes × 100 | Cuántas consultas terminan en venta |

**Rendimiento** según la tasa de interacción: `BAJO` si es menor a 1 %, `ALTO` si es de 3,5 % o más, `MEDIO` en el resto y `SIN_DATOS` si la publicación no tiene métricas. Los umbrales son constantes al inicio de `AnalisisService`, así que se pueden ajustar en un solo lugar.

### Reglas de recomendación

Por publicación:

| Condición | Recomendación |
|---|---|
| Sin métricas | Registrar las métricas (o publicarla primero, si es borrador o está programada) |
| Alcance 0 | Verificar que se publicó y probar otro horario o hashtags locales |
| Interacción < 1 % | Formato más visual (reel, carrusel) y cerrar con una pregunta o llamado a la acción |
| Interacción ≥ 3,5 % | Repetir ese formato con otros productos |
| 0 mensajes | Agregar un llamado a la acción claro (por ejemplo, el WhatsApp) |
| Conversión < 10 % | Responder más rápido e incluir precio y medios de pago |
| Conversión ≥ 30 % | Conseguir más alcance (pauta o colaboraciones) |
| El objetivo es `INCREMENTAR_VENTAS` y hubo 0 ventas | Mostrar producto, precio y cómo comprar |
| Alcance menor a la mitad del promedio del negocio | Probar otro día u hora |
| Interacción 20 % por encima del promedio del negocio | Usarla como referencia |

Del negocio (en el periodo): publicaciones publicadas sin métricas, borradores sin programar, el formato con mejor interacción frente al peor, el día de la semana con mejor interacción, conversión general baja e interacción general baja.

`AnalisisServiceTest` comprueba estas reglas con un escenario conocido: un reel con buen rendimiento, un post con rendimiento bajo y un borrador sin métricas.

## 8. Ideas de contenido

Cubre el requisito RF07: generar sugerencias de contenido y textos iniciales según la información del negocio, el producto seleccionado y el objetivo de marketing. Igual que el análisis, **no usa IA**: `IdeaContenidoService` tiene plantillas fijas y reemplaza sus marcadores con datos guardados. No crea tablas; las ideas se generan en cada consulta.

| Método | Ruta | Devuelve |
|---|---|---|
| GET | `/api/v1/objetivos` | Los cuatro objetivos de marketing, con su valor y su descripción |
| GET | `/api/v1/negocios/{id}/ideas?objetivo=&productoId=` | Tres ideas, cada una con formato, título, texto inicial y hashtags |

Los objetivos son los cuatro de la propuesta (RF04, enum `ObjetivoMarketing`): `AUMENTAR_CONSULTAS`, `PROMOCIONAR_PRODUCTOS`, `MEJORAR_INTERACCION` e `INCREMENTAR_VENTAS`. Es el mismo enum que usa el campo `objetivo` de cada publicación. `objetivo` es obligatorio; `productoId` es opcional y, si no se envía, las ideas hablan de "nuestros productos".

**Cómo se arma cada idea:**

1. Cada objetivo tiene tres plantillas, cada una en un formato distinto (post, historia, reel o carrusel).
2. Los marcadores se reemplazan así: `{negocio}` con el nombre del negocio, `{categoria}` con su categoría, `{producto}` con el nombre del producto y `{detalle}` con su descripción (o "calidad y atención personalizada" si no tiene).
3. Los hashtags salen del nombre del negocio, la categoría y el producto, sin tildes ni espacios ("Café Central" → `#CafeCentral`), más uno fijo por objetivo (`#Escribenos`, `#Novedad`, `#Comenta`, `#Promocion`).

Ejemplo: `GET /api/v1/negocios/1/ideas?objetivo=INCREMENTAR_VENTAS&productoId=2`

```json
{
  "formato": "Post",
  "titulo": "Oferta por tiempo limitado",
  "texto": "Solo esta semana: Pan de queso con precio especial en Café Central (Pan artesanal relleno). Escríbenos para apartar el tuyo.",
  "hashtags": ["#CafeCentral", "#Cafeteria", "#PanDeQueso", "#Promocion"]
}
```

Errores: un objetivo inexistente, un objetivo que falta o un producto de otro negocio responden **400**; un negocio o producto inexistente, **404**. `IdeaContenidoServiceTest` comprueba el reemplazo de marcadores, los hashtags, las plantillas de cada objetivo y estos errores.

## 9. Swagger

Con la aplicación corriendo: http://localhost:8080/swagger-ui.html

Swagger implementa la especificación **OpenAPI 3**: genera la documentación a partir del código y permite probar cada endpoint desde el navegador. La librería es `springdoc-openapi-starter-webmvc-ui` en su **versión 3.x**, porque la 2.x no es compatible con Spring Boot 4.

| Anotación | Uso en el proyecto |
|---|---|
| `@Tag` | Agrupa los endpoints de cada controlador (Negocios, Productos, Publicaciones, Métricas, Usuarios, Análisis, Ideas de contenido) |
| `@Operation` | Resumen y descripción de cada endpoint |
| `@ApiResponses` / `@ApiResponse` | Códigos posibles de cada endpoint (200, 201, 204, 400, 401, 404, 409) |
| `@Parameter` | Descripción de los `{id}` de la URL |

`OpenApiConfig` define el título, la versión y la descripción que aparecen en la parte superior de Swagger UI.

## 10. Postman

Importar `postman/Impulsa.postman_collection.json`. La variable `baseUrl` ya viene configurada como `http://localhost:8080`.

Tiene 49 peticiones en el orden recomendado. Un script de la colección agrega a cada petición el encabezado `X-Usuario-Id` con el usuario registrado (o el del login):

1. **Usuarios:** registro, email repetido (409), datos inválidos (400), login correcto, contraseña incorrecta (401), usuario inexistente (404), listar y consultar.
2. **Negocios:** CRUD, errores y el 401 sin sesión.
3. **Productos:** usan el `negocioId` creado.
4. **Publicaciones:** estado `BORRADOR`, `PROGRAMADA` o `PUBLICADA`, y uno de los 4 objetivos de marketing.
5. **Métricas:** usan el `publicacionId` creado.
6. **Análisis:** analiza la publicación creada; estadísticas (completas y por periodo), comparación por ventas, historial y los errores 400 y 404.
7. **Ideas de contenido:** lista los objetivos, genera ideas con y sin producto y muestra los errores 400 y 404.
8. **Eliminar:** primero muestra el 409 al borrar un negocio con dependientes, luego borra en orden métrica → publicación → producto → negocio.

Cada petición guarda en variables los ids que usan las siguientes, así que la colección se puede correr completa con el *Collection Runner*.

## 11. Frontend

HTML, CSS y JavaScript sin frameworks en `src/main/resources/static/`, servidos por el mismo Spring Boot. Se abre en http://localhost:8080.

Si el `index.html` se abre desde otro servidor local (el navegador integrado de IntelliJ en `:63342`, Live Server en `:5500`…), el frontend apunta igual al backend en `localhost:8080`; `CorsConfig` permite esas peticiones desde cualquier puerto de `localhost`. El backend tiene que estar corriendo.

- Pantallas de registro y login que consumen `/api/v1/usuarios`.
- CRUD de negocios, productos, publicaciones y métricas, con listas desplegables para elegir el negocio o la publicación relacionada, el estado y el objetivo de marketing.
- Pestaña **Calendario** (RF06): muestra por mes las publicaciones del negocio en su fecha prevista, con su formato y objetivo y un color según el estado (borrador, programada o publicada). Al hacer clic en una se abre su análisis. Se arma en el navegador con `GET /api/v1/publicaciones`, así que no necesita un endpoint nuevo.
- Pestaña **Análisis**: se elige el negocio y, si se quiere, un periodo. Muestra indicadores, recomendaciones, rendimiento por formato, mejor publicación, comparación (con selector de criterio) e historial.
- Pestaña **Ideas**: se eligen el negocio, el producto (opcional) y el objetivo, y muestra tres ideas con su formato, texto y hashtags, cada una con un botón para copiar el texto.
- Botón **Analizar** en las tablas de publicaciones y métricas, que abre el análisis de esa publicación.
- Lista de usuarios registrados (sin contraseñas).
- Muestra los mensajes de error que devuelve el `GlobalExceptionHandler`.

El frontend recuerda qué usuario inició sesión (`sessionStorage`) y envía su id en el encabezado `X-Usuario-Id`, así que cada usuario solo ve sus negocios (ver [sección 6](#6-registro-login-y-contraseñas)). No es una autenticación con tokens: proteger las rutas con Spring Security y JWT es la siguiente mejora natural.

## 12. Decisiones de diseño y preguntas frecuentes

- **¿Por qué inyección por constructor?** Las dependencias son obligatorias e inmutables (`final`) y es fácil probarlas.
- **¿Qué hace `JpaRepository`?** Entrega un CRUD completo sin escribir SQL; Spring genera la implementación.
- **¿Por qué `LAZY`?** Solo carga el negocio cuando se necesita, lo que mejora el rendimiento.
- **¿Por qué `@Transactional`?** Si algo falla a la mitad, se revierte todo.
- **¿Por qué `Metrica` es `@ManyToOne` y no `@OneToOne`?** Una publicación puede tener varias mediciones a lo largo del tiempo.
- **¿Por qué la guía de MariaDB se adaptó en vez de copiarse?** La guía crea las tablas `usuarios/productos/compras` con SQL nativo en los controladores. Impulsa ya tenía su propio dominio y una arquitectura en capas, así que se aplicaron los mismos conceptos (driver, `application.properties`, llaves foráneas, `CHECK`, `ENUM`) a sus tablas.
- **¿Qué papel juega cada tipo de criptografía en una app?**
  - **Cifrado simétrico (AES):** usa la misma clave para cifrar y descifrar. Sirve para proteger datos guardados, como documentos o copias de seguridad.
  - **Cifrado asimétrico (RSA, ECC):** usa una clave pública y una privada. Se usa en HTTPS/TLS para intercambiar claves de forma segura y en las firmas digitales.
  - **Hashing:** BCrypt (o Argon2) para contraseñas; SHA-256 para verificar integridad. MD5 y SHA-1 se consideran inseguros.
- **¿Para qué es H2?** Solo para los tests: es una base de datos en memoria que se crea y se borra en cada ejecución, así los tests no dependen de MySQL.
