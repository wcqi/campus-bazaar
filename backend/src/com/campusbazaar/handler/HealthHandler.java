package com.campusbazaar.handler;

import com.campusbazaar.common.HttpUtil;
import com.campusbazaar.config.DatabaseConfig;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查接口处理器：GET /api/health
 * 用于快速验证 HttpServer 是否启动成功，以及 MySQL 数据库连接是否正常。
 */
public class HealthHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (HttpUtil.handleCorsPreflight(exchange)) {
            return;
        }
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            HttpUtil.sendError(exchange, 405, "仅支持 GET 请求");
            return;
        }

        try (Connection c = DatabaseConfig.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT 1");
             ResultSet rs = ps.executeQuery()) {
            boolean dbOk = rs.next();
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("service", "CampusBazaar");
            data.put("database", dbOk ? "UP" : "DOWN");
            data.put("time", LocalDateTime.now());
            HttpUtil.sendSuccess(exchange, "服务运行正常", data);
        } catch (Exception e) {
            e.printStackTrace();
            HttpUtil.sendError(exchange, 500, "数据库连接失败: " + e.getMessage());
        }
    }
}
