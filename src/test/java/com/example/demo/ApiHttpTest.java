package com.example.demo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

// Levanta el servidor real en un puerto libre y le hace peticiones HTTP, como Postman o el frontend
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiHttpTest {

    @Autowired
    private Environment env;

    private final HttpClient http = HttpClient.newHttpClient();

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(path)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    // Petición con sesión: envía el id del usuario como lo hace el frontend después del login
    private HttpResponse<String> get(String path, String usuarioId) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(path)).header("X-Usuario-Id", usuarioId).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String json) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String json, String usuarioId) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .header("X-Usuario-Id", usuarioId)
                .POST(HttpRequest.BodyPublishers.ofString(json)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> put(String path, String json, String usuarioId) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .header("X-Usuario-Id", usuarioId)
                .PUT(HttpRequest.BodyPublishers.ofString(json)).build(), HttpResponse.BodyHandlers.ofString());
    }

    // Registra un usuario y devuelve su id (sacado del JSON de respuesta)
    private String registrar(String email) throws Exception {
        HttpResponse<String> r = post("/api/v1/usuarios", "{\"nombre\":\"Usuario\",\"email\":\"" + email + "\",\"password\":\"secreto123\"}");
        assertEquals(201, r.statusCode());
        return idDe(r.body());
    }

    private static String idDe(String json) {
        return json.replaceAll("(?s).*?\"id\":(\\d+).*", "$1");
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + env.getProperty("local.server.port") + path);
    }

    @Test
    void swaggerDocumentaTodosLosEndpoints() throws Exception {
        HttpResponse<String> docs = get("/v3/api-docs");

        assertEquals(200, docs.statusCode());
        for (String ruta : new String[]{"/api/v1/negocios", "/api/v1/productos", "/api/v1/publicaciones",
                "/api/v1/metricas", "/api/v1/usuarios", "/api/v1/usuarios/login"}) {
            assertTrue(docs.body().contains("\"" + ruta + "\""), "Falta " + ruta + " en Swagger");
        }
        assertEquals(200, get("/swagger-ui/index.html").statusCode());
    }

    @Test
    void sirveElFrontend() throws Exception {
        assertEquals(200, get("/").statusCode());
        assertEquals(200, get("/app.js").statusCode());
        assertEquals(200, get("/styles.css").statusCode());
    }

    @Test
    void permiteElFrontendAbiertoDesdeOtroPuertoLocal() throws Exception {
        // Preflight que hace el navegador cuando el index.html se abre desde IntelliJ (:63342)
        HttpResponse<String> preflight = http.send(HttpRequest.newBuilder(uri("/api/v1/usuarios"))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", "http://localhost:63342")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "content-type")
                .build(), HttpResponse.BodyHandlers.ofString());

        assertEquals(200, preflight.statusCode());
        assertEquals("http://localhost:63342",
                preflight.headers().firstValue("Access-Control-Allow-Origin").orElse(null));
    }

    @Test
    void registroLoginYCrudPorHttp() throws Exception {
        HttpResponse<String> registro = post("/api/v1/usuarios", "{\"nombre\":\"Juan\",\"email\":\"juan@http.com\",\"password\":\"secreto123\"}");
        assertEquals(201, registro.statusCode());
        String juan = idDe(registro.body());
        assertEquals(409, post("/api/v1/usuarios", "{\"nombre\":\"Juan\",\"email\":\"juan@http.com\",\"password\":\"secreto123\"}").statusCode());
        assertEquals(200, post("/api/v1/usuarios/login", "{\"email\":\"juan@http.com\",\"password\":\"secreto123\"}").statusCode());
        assertEquals(401, post("/api/v1/usuarios/login", "{\"email\":\"juan@http.com\",\"password\":\"mala\"}").statusCode());
        assertFalse(get("/api/v1/usuarios").body().contains("password"), "La API no debe exponer la contraseña");

        HttpResponse<String> negocio = post("/api/v1/negocios", "{\"nombre\":\"Café\",\"categoria\":\"Comida\"}", juan);
        assertEquals(201, negocio.statusCode());
        assertEquals(400, post("/api/v1/productos", "{\"descripcion\":\"sin nombre\"}", juan).statusCode());
        assertEquals(404, post("/api/v1/productos", "{\"nombre\":\"Latte\",\"negocioId\":99999}", juan).statusCode());
        // Un texto más largo que la columna responde 400 con el campo, no un 409 de la base de datos
        HttpResponse<String> largo = post("/api/v1/negocios", "{\"nombre\":\"" + "x".repeat(300) + "\",\"categoria\":\"Comida\"}", juan);
        assertEquals(400, largo.statusCode());
        assertTrue(largo.body().contains("nombre"));
    }

    @Test
    void cadaUsuarioSoloVeSusNegocios() throws Exception {
        String ana = registrar("ana@http.com");
        String luis = registrar("luis@http.com");
        String negocioDeAna = idDe(post("/api/v1/negocios", "{\"nombre\":\"Panadería de Ana\",\"categoria\":\"Panadería\"}", ana).body());

        assertTrue(get("/api/v1/negocios", ana).body().contains("Panadería de Ana"));
        assertFalse(get("/api/v1/negocios", luis).body().contains("Panadería de Ana"));
        assertEquals(200, get("/api/v1/negocios/" + negocioDeAna, ana).statusCode());
        assertEquals(404, get("/api/v1/negocios/" + negocioDeAna, luis).statusCode());
        // Luis tampoco puede colgar productos en el negocio de Ana
        assertEquals(404, post("/api/v1/productos", "{\"nombre\":\"Pan\",\"negocioId\":" + negocioDeAna + "}", luis).statusCode());

        // Sin sesión, o con un usuario que no existe, responde 401
        assertEquals(401, get("/api/v1/negocios").statusCode());
        assertEquals(401, post("/api/v1/negocios", "{\"nombre\":\"X\",\"categoria\":\"Y\"}", "999999").statusCode());
    }

    @Test
    void soloLasPublicacionesYaSubidasAceptanMetricas() throws Exception {
        String usuario = registrar("ciclo@http.com");
        String negocio = idDe(post("/api/v1/negocios", "{\"nombre\":\"Tienda\",\"categoria\":\"Ropa\"}", usuario).body());
        String hoy = LocalDate.now().toString();
        String manana = LocalDate.now().plusDays(1).toString();
        String programada = "{\"fechaPrevista\":\"" + manana + "\",\"formato\":\"Reel\",\"objetivo\":\"INCREMENTAR_VENTAS\","
                + "\"estado\":\"PROGRAMADA\",\"negocioId\":" + negocio + "}";
        String publicacion = idDe(post("/api/v1/publicaciones", programada, usuario).body());
        String metrica = "{\"alcance\":100,\"interacciones\":5,\"mensajesRecibidos\":2,\"ventas\":1,\"publicacionId\":" + publicacion + "}";

        // Un video que aún no se ha subido no puede tener métricas
        assertEquals(400, post("/api/v1/metricas", metrica, usuario).statusCode());
        // Tampoco puede marcarse como publicado con fecha futura
        assertEquals(400, put("/api/v1/publicaciones/" + publicacion, programada.replace("PROGRAMADA", "PUBLICADA"), usuario).statusCode());

        // Ya subido hoy: ahora sí acepta métricas
        String publicada = programada.replace("PROGRAMADA", "PUBLICADA").replace(manana, hoy);
        assertEquals(200, put("/api/v1/publicaciones/" + publicacion, publicada, usuario).statusCode());
        assertEquals(201, post("/api/v1/metricas", metrica, usuario).statusCode());
        // Y con métricas ya no puede volver a programada
        assertEquals(400, put("/api/v1/publicaciones/" + publicacion, programada, usuario).statusCode());
    }
}
