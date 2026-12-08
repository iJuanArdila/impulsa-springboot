package com.example.demo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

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

    private HttpResponse<String> post(String path, String json) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build(), HttpResponse.BodyHandlers.ofString());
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
        assertEquals(201, post("/api/v1/usuarios", "{\"nombre\":\"Juan\",\"email\":\"juan@http.com\",\"password\":\"secreto123\"}").statusCode());
        assertEquals(409, post("/api/v1/usuarios", "{\"nombre\":\"Juan\",\"email\":\"juan@http.com\",\"password\":\"secreto123\"}").statusCode());
        assertEquals(200, post("/api/v1/usuarios/login", "{\"email\":\"juan@http.com\",\"password\":\"secreto123\"}").statusCode());
        assertEquals(401, post("/api/v1/usuarios/login", "{\"email\":\"juan@http.com\",\"password\":\"mala\"}").statusCode());
        assertFalse(get("/api/v1/usuarios").body().contains("password"), "La API no debe exponer la contraseña");

        HttpResponse<String> negocio = post("/api/v1/negocios", "{\"nombre\":\"Café\",\"categoria\":\"Comida\"}");
        assertEquals(201, negocio.statusCode());
        assertEquals(400, post("/api/v1/productos", "{\"descripcion\":\"sin nombre\"}").statusCode());
        assertEquals(404, post("/api/v1/productos", "{\"nombre\":\"Latte\",\"negocioId\":99999}").statusCode());
    }
}
