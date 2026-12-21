package com.campus.service.core.pattern.observer;

import com.campus.service.core.model.SupportTicket;
import com.campus.service.core.model.Technician;
import com.campus.service.core.repository.TechnicianRepository;
import com.google.gson.Gson;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Somut Gözlemci 2: Gerçek Zamanlı SSE Yayıncı Gözlemcisi (Observer Pattern).
 *
 * <p>Bağlı olan tüm mobil takip ekranlarına ({@code /}) ve masaüstü kontrol merkezlerine ({@code /dashboard})
 * Server-Sent Events ({@code GET /api/stream}) üzerinden sayfa yenilemeye gerek kalmadan anlık JSON olayları iter.</p>
 */
public class LiveDashboardObserver implements TicketObserver {
    private final List<SseClient> clients = new CopyOnWriteArrayList<>();
    private final TechnicianRepository technicianRepository;
    private final Gson gson = new Gson();

    public LiveDashboardObserver(TechnicianRepository technicianRepository) {
        this.technicianRepository = technicianRepository;
    }

    public SseClient registerClient(OutputStream outputStream) {
        SseClient client = new SseClient(outputStream);
        clients.add(client);
        return client;
    }

    public void unregisterClient(SseClient client) {
        clients.remove(client);
        client.closeQuietly();
    }

    public int getActiveClientCount() {
        return clients.size();
    }

    @Override
    public void update(SupportTicket ticket, String eventType, String sourceComponent, String message) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("eventType", eventType);
        payload.put("sourceComponent", sourceComponent != null ? sourceComponent : "LiveDashboardObserver");
        payload.put("observer", "LiveDashboardObserver");
        payload.put("message", message);
        payload.put("timestamp", LocalDateTime.now().format(SupportTicket.ISO_FORMATTER));

        if (ticket != null) {
            payload.put("ticketId", ticket.getId());
            payload.put("ticketCode", ticket.getTicketCode());
            payload.put("ticketClass", ticket.getSimpleClassName());
            payload.put("ticketType", ticket.getTicketType());
            payload.put("status", ticket.getStatus().name());
            payload.put("statusLabel", ticket.getStatus().getDisplayName());
            payload.put("stepOrder", ticket.getStatus().getStepOrder());
            payload.put("priorityScore", ticket.calculatePriorityScore());
            payload.put("difficultyLevel", ticket.getDifficultyLevel());
            payload.put("requesterName", ticket.getRequesterName());
            payload.put("locationOrDevice", ticket.getLocationOrDevice());

            if (ticket.getAssignedTechnicianId() != null) {
                Technician tech = technicianRepository.findById(ticket.getAssignedTechnicianId()).orElse(null);
                if (tech != null) {
                    payload.put("assignedTechnicianId", tech.getId());
                    payload.put("assignedTechnicianName", tech.getFullName());
                    payload.put("assignedTechnicianRank", tech.getRankTitle());
                }
            }
        }

        broadcast("ticket_update", gson.toJson(payload));
    }

    public void sendHeartbeat() {
        byte[] ping = ": heartbeat\n\n".getBytes(StandardCharsets.UTF_8);
        for (SseClient client : clients) {
            if (!client.write(ping)) {
                unregisterClient(client);
            }
        }
    }

    private void broadcast(String eventName, String jsonData) {
        String frame = "event: " + eventName + "\ndata: " + jsonData + "\n\n";
        byte[] bytes = frame.getBytes(StandardCharsets.UTF_8);
        for (SseClient client : clients) {
            if (!client.write(bytes)) {
                unregisterClient(client);
            }
        }
    }

    public static class SseClient {
        private final OutputStream out;
        private volatile boolean closed = false;

        public SseClient(OutputStream out) {
            this.out = out;
        }

        public synchronized boolean write(byte[] data) {
            if (closed) {
                return false;
            }
            try {
                out.write(data);
                out.flush();
                return true;
            } catch (IOException e) {
                closed = true;
                return false;
            }
        }

        public boolean isClosed() {
            return closed;
        }

        public void closeQuietly() {
            closed = true;
            try {
                out.close();
            } catch (IOException ignored) {
            }
        }
    }
}
