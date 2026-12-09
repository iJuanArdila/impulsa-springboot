package com.example.demo.jdbc;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

/**
 * Conexión JDBC "a mano". Las credenciales salen de las variables de entorno o, si no están,
 * del archivo .env de la raíz del proyecto (el mismo que usa Spring Boot). Nunca van escritas en el código.
 */
public class DatabaseConfig {
    private static final Map<String, String> ENV_ARCHIVO = leerEnv();

    private static final String URL = valor("DB_URL", "jdbc:mariadb://localhost:3306/impulsa?allowPublicKeyRetrieval=true");
    private static final String USER = valor("DB_USER", "root");
    private static final String PASSWORD = valor("DB_PASSWORD", null);

    private DatabaseConfig() {
    }

    public static Connection getConnection() throws SQLException {
        if (PASSWORD == null) {
            throw new SQLException("Falta DB_PASSWORD: defínela como variable de entorno o en el archivo .env");
        }
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    private static String valor(String clave, String porDefecto) {
        String env = System.getenv(clave);
        if (env != null) {
            return env;
        }
        return ENV_ARCHIVO.getOrDefault(clave, porDefecto);
    }

    // Lee líneas CLAVE=valor del .env; si no existe, devuelve un mapa vacío
    private static Map<String, String> leerEnv() {
        Map<String, String> valores = new HashMap<>();
        Path archivo = Path.of(".env");
        if (!Files.exists(archivo)) {
            return valores;
        }
        try {
            for (String linea : Files.readAllLines(archivo)) {
                int igual = linea.indexOf('=');
                if (igual > 0 && !linea.startsWith("#")) {
                    valores.put(linea.substring(0, igual).trim(), linea.substring(igual + 1).trim());
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer .env", e);
        }
        return valores;
    }
}
