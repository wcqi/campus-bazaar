package com.campusbazaar.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/** 读取数据库连接配置，并创建 JDBC 连接。 */
public final class DatabaseConfig {
    /** 本地配置文件内容；环境变量的优先级高于该文件。 */
    private static final Properties FILE_PROPERTIES = loadProperties();
    /** MySQL JDBC 连接地址。 */
    private static final String URL = setting("DB_URL", "db.url",
            "jdbc:mysql://localhost:3306/campus_bazaar?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai");
    /** 数据库用户名。 */
    private static final String USER = setting("DB_USER", "db.user", "root");
    /** 数据库密码。 */
    private static final String PASSWORD = setting("DB_PASSWORD", "db.password", "");

    private DatabaseConfig() { }

    private static Properties loadProperties() {
        Properties properties = new Properties();
        // 依次从当前工作目录、backend/ 子目录查找本地配置文件，兼容从项目根目录或 backend 目录启动
        Path path = resolveConfigPath();
        if (path != null) {
            try (InputStream input = Files.newInputStream(path)) {
                properties.load(input);
            } catch (IOException e) {
                throw new IllegalStateException("无法读取 " + path, e);
            }
        }
        return properties;
    }

    private static Path resolveConfigPath() {
        Path direct = Path.of("db.local.properties");
        if (Files.isRegularFile(direct)) {
            return direct;
        }
        Path inBackend = Path.of("backend", "db.local.properties");
        if (Files.isRegularFile(inBackend)) {
            return inBackend;
        }
        return null;
    }

    private static String setting(String env, String property, String fallback) {
        // 先读环境变量，再读本地配置，最后使用代码中的默认值。
        String value = System.getenv(env);
        if (value == null || value.isBlank()) value = FILE_PROPERTIES.getProperty(property);
        return value == null || value.isBlank() ? fallback : value;
    }

    /** 创建一个新的数据库连接；调用方负责在使用完毕后关闭连接。 */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}
