package com.campus.service.core.controller;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * src/main/resources/static altindaki HTML/CSS/JS dosyalarini dogrudan servis eder.
 */
public class StaticFileController implements HttpHandler {

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String resourcePath;

        if ("/".equals(path) || "/mobile".equals(path) || "/mobile/".equals(path)
                || "/index.html".equals(path) || path.startsWith("/device/")) {
            resourcePath = "static/mobile.html";
        } else if ("/dashboard".equals(path) || "/dashboard/".equals(path)) {
            resourcePath = "static/dashboard.html";
        } else {
            String clean = path.startsWith("/") ? path.substring(1) : path;
            if (clean.contains("..")) {
                sendText(exchange, 403, "Erişim reddedildi");
                return;
            }
            resourcePath = "static/" + clean;
        }

        byte[] content = loadResource(resourcePath);
        if (content == null) {
            sendText(exchange, 404, "Sayfa bulunamadı: " + path);
            return;
        }

        exchange.getResponseHeaders().set("Content-Type", detectContentType(resourcePath));
        exchange.getResponseHeaders().set("Cache-Control", "no-cache");
        exchange.sendResponseHeaders(200, content.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(content);
        }
    }

    private byte[] loadResource(String resourcePath) throws IOException {
        // Gelistirme sirasinda dosya degisikliklerini aninda gormek icin once kaynak dizine bak
        Path devPath = Path.of("src", "main", "resources").resolve(resourcePath);
        if (Files.exists(devPath) && Files.isRegularFile(devPath)) {
            return Files.readAllBytes(devPath);
        }
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(resourcePath)) {
            if (is != null) {
                return is.readAllBytes();
            }
        }
        return null;
    }

    private String detectContentType(String path) {
        if (path.endsWith(".html")) return "text/html; charset=UTF-8";
        if (path.endsWith(".css")) return "text/css; charset=UTF-8";
        if (path.endsWith(".js")) return "application/javascript; charset=UTF-8";
        if (path.endsWith(".json")) return "application/json; charset=UTF-8";
        if (path.endsWith(".svg")) return "image/svg+xml";
        if (path.endsWith(".png")) return "image/png";
        return "application/octet-stream";
    }

    private void sendText(HttpExchange exchange, int code, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
        exchange.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
