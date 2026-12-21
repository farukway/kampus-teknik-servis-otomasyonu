package com.campus.service.core.controller;

import com.campus.service.core.model.HardwareIssue;
import com.campus.service.core.model.SoftwareIssue;
import com.campus.service.core.model.SparePart;
import com.campus.service.core.model.SupportTicket;
import com.campus.service.core.model.Technician;
import com.campus.service.core.model.TicketLog;
import com.campus.service.core.model.TicketStatus;
import com.campus.service.core.model.UrgentFacilityIssue;
import com.campus.service.core.model.asset.CampusAsset;
import com.campus.service.core.pattern.observer.LiveDashboardObserver;
import com.campus.service.core.service.TicketService;
import com.campus.service.core.util.JsonUtil;
import com.campus.service.core.util.QrCodeGenerator;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * REST API ve SSE (Server-Sent Events) HTTP uç noktalarını yöneten denetleyici sınıfı.
 *
 * <p><b>OOP Prensibi (Single Responsibility &amp; Loose Coupling):</b> HTTP protokolü ve JSON serileştirme
 * detaylarını iş mantığından ({@link TicketService}) izole eder; istemci ile servis katmanı arasında
 * temiz bir sınır (boundary) oluşturur.</p>
 */
public class ApiController implements HttpHandler {
    private static final Logger LOG = LoggerFactory.getLogger(ApiController.class);
    private final TicketService ticketService;
    private final LiveDashboardObserver liveObserver;
    private final String lanIp;
    private final int port;
    private final String dbUrl;
    private final String mobileBaseUrl;
    private final byte[] qrPngBytes;

    public ApiController(TicketService ticketService,
                         LiveDashboardObserver liveObserver,
                         String lanIp,
                         int port,
                         String dbUrl) {
        this.ticketService = ticketService;
        this.liveObserver = liveObserver;
        this.lanIp = lanIp;
        this.port = port;
        this.dbUrl = dbUrl;
        this.mobileBaseUrl = "http://" + lanIp + ":" + port;
        this.qrPngBytes = QrCodeGenerator.generatePng(this.mobileBaseUrl, 240);
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        addCorsHeaders(exchange.getResponseHeaders());
        String method = exchange.getRequestMethod().toUpperCase();
        String path = exchange.getRequestURI().getPath();

        if ("OPTIONS".equals(method)) {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return;
        }

        try {
            if ("GET".equals(method) && "/api/info".equals(path)) {
                handleInfo(exchange);
            } else if ("GET".equals(method) && "/api/qr".equals(path)) {
                handleQr(exchange, qrPngBytes);
            } else if ("GET".equals(method) && "/api/stream".equals(path)) {
                handleSseStream(exchange);
            } else if ("GET".equals(method) && "/api/logs".equals(path)) {
                handleGetLogs(exchange);
            } else if ("GET".equals(method) && "/api/assets".equals(path)) {
                handleListAssets(exchange);
            } else if ("GET".equals(method) && path.startsWith("/api/assets/")) {
                handleAssetSubRoutes(exchange, path);
            } else if ("GET".equals(method) && "/api/parts".equals(path)) {
                handleListParts(exchange);
            } else if ("GET".equals(method) && "/api/tickets".equals(path)) {
                handleListTickets(exchange);
            } else if ("POST".equals(method) && "/api/tickets".equals(path)) {
                handleCreateTicket(exchange);
            } else if (path.startsWith("/api/tickets/")) {
                handleTicketSubRoutes(exchange, method, path);
            } else {
                sendJson(exchange, 404, Map.of("error", "Endpoint bulunamadı: " + path));
            }
        } catch (IllegalArgumentException e) {
            sendJson(exchange, 400, Map.of("error", e.getMessage()));
        } catch (Exception e) {
            LOG.error("API istegi islenirken beklenmeyen hata ({} {}): {}", method, path, e.getMessage(), e);
            sendJson(exchange, 500, Map.of("error", "Sunucu hatası: " + e.getMessage()));
        }
    }

    private void handleInfo(HttpExchange exchange) throws IOException {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("lanIp", lanIp);
        info.put("port", port);
        info.put("mobileUrl", mobileBaseUrl);
        info.put("dashboardUrl", mobileBaseUrl + "/dashboard");
        info.put("localDashboardUrl", "http://localhost:" + port + "/dashboard");
        info.put("dbUrl", dbUrl);
        info.put("connectedClients", liveObserver.getActiveClientCount());
        sendJson(exchange, 200, info);
    }

    private void handleQr(HttpExchange exchange, byte[] pngBytes) throws IOException {
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "image/png");
        headers.set("Cache-Control", "public, max-age=300");
        exchange.sendResponseHeaders(200, pngBytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(pngBytes);
        }
    }

    private void handleSseStream(HttpExchange exchange) throws IOException {
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "text/event-stream; charset=UTF-8");
        headers.set("Cache-Control", "no-cache");
        headers.set("Connection", "keep-alive");
        headers.set("X-Accel-Buffering", "no");
        exchange.sendResponseHeaders(200, 0);

        OutputStream out = exchange.getResponseBody();
        LiveDashboardObserver.SseClient client = liveObserver.registerClient(out);

        String welcome = "event: connected\ndata: {\"status\":\"connected\",\"observer\":\"LiveDashboardObserver\"}\n\n";
        if (!client.write(welcome.getBytes(StandardCharsets.UTF_8))) {
            liveObserver.unregisterClient(client);
            return;
        }

        try {
            while (!client.isClosed()) {
                Thread.sleep(1000);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            liveObserver.unregisterClient(client);
        }
    }

    private void handleGetLogs(HttpExchange exchange) throws IOException {
        List<TicketLog> logs = ticketService.getRecentLogs(60);
        List<Map<String, Object>> dtos = new ArrayList<>();
        for (TicketLog log : logs) {
            dtos.add(JsonUtil.toLogDto(log));
        }
        sendJson(exchange, 200, Map.of("logs", dtos));
    }

    private void handleListAssets(HttpExchange exchange) throws IOException {
        List<Map<String, Object>> dtos = new ArrayList<>();
        for (CampusAsset asset : ticketService.getAllAssets()) {
            dtos.add(JsonUtil.toAssetDto(asset, mobileBaseUrl));
        }
        sendJson(exchange, 200, Map.of("assets", dtos));
    }

    private void handleAssetSubRoutes(HttpExchange exchange, String path) throws IOException {
        String sub = path.substring("/api/assets/".length());
        String[] parts = sub.split("/");
        String assetCode = parts[0];

        Optional<CampusAsset> opt = ticketService.findAssetByCode(assetCode);
        if (opt.isEmpty()) {
            sendJson(exchange, 404, Map.of("error", "Demirbaş bulunamadı: " + assetCode));
            return;
        }
        CampusAsset asset = opt.get();

        if (parts.length == 2 && "qr".equalsIgnoreCase(parts[1])) {
            byte[] png = QrCodeGenerator.generatePng(mobileBaseUrl + "/device/" + asset.getAssetCode(), 220);
            handleQr(exchange, png);
            return;
        }

        sendJson(exchange, 200, Map.of("asset", JsonUtil.toAssetDto(asset, mobileBaseUrl)));
    }

    private void handleListParts(HttpExchange exchange) throws IOException {
        List<Map<String, Object>> dtos = new ArrayList<>();
        for (SparePart p : ticketService.getAllSpareParts()) {
            dtos.add(JsonUtil.toSparePartDto(p));
        }
        sendJson(exchange, 200, Map.of("parts", dtos));
    }

    private void handleListTickets(HttpExchange exchange) throws IOException {
        List<SupportTicket> tickets = ticketService.getAllTicketsSorted();
        Map<Long, Technician> techMap = ticketService.getTechnicianMap();

        List<Map<String, Object>> ticketDtos = new ArrayList<>();
        int openCount = 0;
        int urgentCount = 0;
        int inProgressCount = 0;
        int resolvedCount = 0;

        for (SupportTicket t : tickets) {
            Technician tech = t.getAssignedTechnicianId() != null ? techMap.get(t.getAssignedTechnicianId()) : null;
            ticketDtos.add(JsonUtil.toTicketDto(t, tech));

            if (t.getStatus() == TicketStatus.RESOLVED) {
                resolvedCount++;
            } else {
                openCount++;
                if (t.isUrgentBadgeRequired()) {
                    urgentCount++;
                }
                if (t.getStatus() == TicketStatus.IN_PROGRESS) {
                    inProgressCount++;
                }
            }
        }

        List<Map<String, Object>> techDtos = new ArrayList<>();
        for (Technician tech : ticketService.getAllTechnicians()) {
            techDtos.add(JsonUtil.toTechnicianDto(tech));
        }

        List<Map<String, Object>> partDtos = new ArrayList<>();
        for (SparePart p : ticketService.getAllSpareParts()) {
            partDtos.add(JsonUtil.toSparePartDto(p));
        }

        List<Map<String, Object>> assetDtos = new ArrayList<>();
        for (CampusAsset a : ticketService.getAllAssets()) {
            assetDtos.add(JsonUtil.toAssetDto(a, mobileBaseUrl));
        }

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("total", tickets.size());
        stats.put("open", openCount);
        stats.put("urgent", urgentCount);
        stats.put("inProgress", inProgressCount);
        stats.put("resolved", resolvedCount);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("tickets", ticketDtos);
        response.put("technicians", techDtos);
        response.put("parts", partDtos);
        response.put("assets", assetDtos);
        response.put("stats", stats);
        sendJson(exchange, 200, response);
    }

    private void handleCreateTicket(HttpExchange exchange) throws IOException {
        String body = readBody(exchange);
        if (body.isBlank()) {
            throw new IllegalArgumentException("İstek gövdesi boş olamaz.");
        }
        JsonObject json = JsonParser.parseString(body).getAsJsonObject();

        String ticketType = getString(json, "ticketType", "SOFTWARE").toUpperCase();
        String requesterName = getString(json, "requesterName", "");
        String locationOrDevice = getString(json, "locationOrDevice", "");
        String description = getString(json, "description", "");
        String assetCode = getString(json, "assetCode", "");
        int difficultyLevel = getInt(json, "difficultyLevel", 4);

        if (requesterName.isBlank() || locationOrDevice.isBlank() || description.isBlank()) {
            throw new IllegalArgumentException("Ad Soyad, Konum/Cihaz ve Açıklama alanları zorunludur.");
        }

        SupportTicket ticket;
        switch (ticketType) {
            case "HARDWARE":
                double cost = getDouble(json, "estimatedPartCost", 0.0);
                boolean warranty = getBoolean(json, "underWarranty", false);
                ticket = new HardwareIssue(requesterName, locationOrDevice, description, difficultyLevel, cost, warranty);
                break;
            case "URGENT_FACILITY":
                String block = getString(json, "buildingBlock", "Merkez Blok");
                int sla = getInt(json, "slaMinutes", 30);
                ticket = new UrgentFacilityIssue(requesterName, locationOrDevice, description, difficultyLevel, block, sla);
                break;
            case "SOFTWARE":
            default:
                String os = getString(json, "operatingSystem", "Windows 11");
                boolean remote = getBoolean(json, "remoteAccessAllowed", true);
                ticket = new SoftwareIssue(requesterName, locationOrDevice, description, difficultyLevel, os, remote);
                break;
        }

        if (!assetCode.isBlank()) {
            ticket.setAssetCode(assetCode);
        }

        TicketService.CreateTicketResult result = ticketService.createTicket(ticket);
        List<TicketLog> logs = ticketService.getLogsForTicket(result.ticket().getTicketCode());
        List<Map<String, Object>> logDtos = new ArrayList<>();
        for (TicketLog log : logs) {
            logDtos.add(JsonUtil.toLogDto(log));
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("ticket", JsonUtil.toTicketDto(result.ticket(), result.assignedTechnician()));
        response.put("chainTrace", result.chainTrace());
        response.put("logs", logDtos);
        if (result.linkedAsset() != null) {
            response.put("asset", JsonUtil.toAssetDto(result.linkedAsset(), mobileBaseUrl));
        }
        sendJson(exchange, 201, response);
    }

    private void handleTicketSubRoutes(HttpExchange exchange, String method, String path) throws IOException {
        String sub = path.substring("/api/tickets/".length());
        String[] parts = sub.split("/");

        if (parts.length == 1 && "GET".equals(method)) {
            String idOrCode = parts[0];
            Optional<SupportTicket> opt = ticketService.findTicketByIdOrCode(idOrCode);
            if (opt.isEmpty()) {
                sendJson(exchange, 404, Map.of("error", "Talep bulunamadı: " + idOrCode));
                return;
            }
            SupportTicket ticket = opt.get();
            Technician tech = ticket.getAssignedTechnicianId() != null
                    ? ticketService.getTechnicianMap().get(ticket.getAssignedTechnicianId()) : null;
            List<Map<String, Object>> logDtos = new ArrayList<>();
            for (TicketLog log : ticketService.getLogsForTicket(ticket.getTicketCode())) {
                logDtos.add(JsonUtil.toLogDto(log));
            }
            Map<String, Object> resp = new LinkedHashMap<>();
            resp.put("ticket", JsonUtil.toTicketDto(ticket, tech));
            resp.put("logs", logDtos);
            sendJson(exchange, 200, resp);
            return;
        }

        if (parts.length == 2) {
            long id = Long.parseLong(parts[0]);
            String action = parts[1].toLowerCase();

            if ("status".equals(action) && ("PATCH".equals(method) || "POST".equals(method))) {
                JsonObject json = JsonParser.parseString(readBody(exchange)).getAsJsonObject();
                TicketStatus newStatus = TicketStatus.valueOf(getString(json, "status", "").toUpperCase());
                Optional<SupportTicket> updated = ticketService.updateStatus(id, newStatus);
                if (updated.isEmpty()) {
                    sendJson(exchange, 404, Map.of("error", "Talep bulunamadı: " + id));
                    return;
                }
                sendTicketDto(exchange, updated.get());
                return;
            }

            if ("escalate".equals(action) && "POST".equals(method)) {
                Optional<SupportTicket> updated = ticketService.escalateToSenior(id);
                if (updated.isEmpty()) {
                    sendJson(exchange, 404, Map.of("error", "Talep bulunamadı: " + id));
                    return;
                }
                sendTicketDto(exchange, updated.get());
                return;
            }

            if (("parts".equals(action) || "part".equals(action)) && "POST".equals(method)) {
                JsonObject json = JsonParser.parseString(readBody(exchange)).getAsJsonObject();
                long partId = getInt(json, "partId", 0);
                SupportTicket updated = ticketService.requestSparePart(id, partId);
                sendTicketDto(exchange, updated);
                return;
            }

            if (("approve-part".equals(action) || "approve".equals(action)) && "POST".equals(method)) {
                SupportTicket updated = ticketService.approveSparePart(id);
                sendTicketDto(exchange, updated);
                return;
            }

            if ("expire-sla".equals(action) && "POST".equals(method)) {
                SupportTicket updated = ticketService.forceExpireSla(id);
                sendTicketDto(exchange, updated);
                return;
            }

            if ("rate".equals(action) && "POST".equals(method)) {
                JsonObject json = JsonParser.parseString(readBody(exchange)).getAsJsonObject();
                int rating = getInt(json, "rating", 0);
                String comment = getString(json, "comment", "");
                SupportTicket updated = ticketService.rateTicket(id, rating, comment);
                sendTicketDto(exchange, updated);
                return;
            }
        }

        sendJson(exchange, 404, Map.of("error", "Geçersiz istek yolu: " + method + " " + path));
    }

    private void sendTicketDto(HttpExchange exchange, SupportTicket ticket) throws IOException {
        Technician tech = ticket.getAssignedTechnicianId() != null
                ? ticketService.getTechnicianMap().get(ticket.getAssignedTechnicianId()) : null;
        sendJson(exchange, 200, Map.of("ticket", JsonUtil.toTicketDto(ticket, tech)));
    }

    private void addCorsHeaders(Headers headers) {
        headers.set("Access-Control-Allow-Origin", "*");
        headers.set("Access-Control-Allow-Methods", "GET, POST, PATCH, PUT, DELETE, OPTIONS");
        headers.set("Access-Control-Allow-Headers", "Content-Type, Accept");
    }

    private void sendJson(HttpExchange exchange, int statusCode, Object body) throws IOException {
        byte[] bytes = JsonUtil.GSON.toJson(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String readBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private String getString(JsonObject obj, String key, String def) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsString() : def;
    }

    private int getInt(JsonObject obj, String key, int def) {
        try {
            return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsInt() : def;
        } catch (Exception e) {
            return def;
        }
    }

    private double getDouble(JsonObject obj, String key, double def) {
        try {
            return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsDouble() : def;
        } catch (Exception e) {
            return def;
        }
    }

    private boolean getBoolean(JsonObject obj, String key, boolean def) {
        try {
            return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsBoolean() : def;
        } catch (Exception e) {
            return def;
        }
    }
}
