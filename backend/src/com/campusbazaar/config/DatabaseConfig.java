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
        // 配置文件按程序启动时的当前工作目录查找；文件不存在时使用默认值。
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
