package com.campusbazaar;

import com.campusbazaar.handler.CategoryHandler;
import com.campusbazaar.handler.HealthHandler;
import com.campusbazaar.handler.ProductHandler;
import com.campusbazaar.service.ProductService;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/**
 * 拾物集市（CampusBazaar）后端服务启动入口。
 * 使用 Java 标准库自带的 HttpServer 对外提供 HTTP + JSON 接口。
 */
public class Main {
    private static final int DEFAULT_PORT = 8080;

    public static void main(String[] args) throws IOException {
        int port = resolvePort();
        ProductService productService = new ProductService();

        // 创建监听指定端口的 HttpServer，backlog=0 表示使用系统默认连接队列长度
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        // 注册各功能路由；注意 /api/products 会同时匹配 /api/products 和 /api/products/{id}
        server.createContext("/api/health", new HealthHandler());
        server.createContext("/api/categories", new CategoryHandler(productService));
        server.createContext("/api/products", new ProductHandler(productService));

        // 使用固定大小线程池并发处理请求，避免单线程阻塞
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();

        System.out.println("====================================================");
        System.out.println("  拾物集市（CampusBazaar）后端服务已启动！");
        System.out.println("  监听地址: http://localhost:" + port);
        System.out.println("  健康检查: http://localhost:" + port + "/api/health");
        System.out.println("  商品分类: http://localhost:" + port + "/api/categories");
        System.out.println("  商品列表: http://localhost:" + port + "/api/products");
        System.out.println("  按 Ctrl + C 可停止服务");
        System.out.println("====================================================");
    }

    private static int resolvePort() {
        String rawPort = System.getenv("SERVER_PORT");
        if (rawPort == null || rawPort.isBlank()) {
            return DEFAULT_PORT;
        }
        try {
            int port = Integer.parseInt(rawPort.trim());
            return (port > 0 && port <= 65535) ? port : DEFAULT_PORT;
        } catch (NumberFormatException e) {
            return DEFAULT_PORT;
        }
    }
}
