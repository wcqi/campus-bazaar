package com.campusbazaar.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/** Loads database settings from environment variables, then db.local.properties. */
public final class DatabaseConfig {
    private static final Properties FILE_PROPERTIES = loadProperties();
    private static final String URL = setting("DB_URL", "db.url",
            "jdbc:mysql://localhost:3306/campus_bazaar?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai");
    private static final String USER = setting("DB_USER", "db.user", "root");
    private static final String PASSWORD = setting("DB_PASSWORD", "db.password", "");

    private DatabaseConfig() { }

    private static Properties loadProperties() {
        Properties properties = new Properties();
        Path path = Path.of("db.local.properties");
        if (Files.isRegularFile(path)) {
            try (InputStream input = Files.newInputStream(path)) {
                properties.load(input);
            } catch (IOException e) {
                throw new IllegalStateException("无法读取 db.local.properties", e);
            }
        }
        return properties;
    }

    private static String setting(String env, String property, String fallback) {
        String value = System.getenv(env);
        if (value == null || value.isBlank()) value = FILE_PROPERTIES.getProperty(property);
        return value == null || value.isBlank() ? fallback : value;
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}
