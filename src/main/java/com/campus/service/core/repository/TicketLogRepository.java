package com.campus.service.core.repository;

import com.campus.service.core.model.SupportTicket;
import com.campus.service.core.model.TicketLog;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Tasarım deseni adımlarının ve durum değişikliklerinin SQL {@code ticket_logs} denetim
 * tablosuna kalıcı olarak yazılmasını ve sorgulanmasını sağlayan veri erişim sınıfı.
 */
public class TicketLogRepository {
    private final DatabaseManager dbManager;

    public TicketLogRepository(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    public TicketLog insert(Long ticketId, String ticketCode, String sourceComponent, String eventType, String message) {
        LocalDateTime now = LocalDateTime.now();
        String sql = "INSERT INTO ticket_logs (ticket_id, ticket_code, source_component, event_type, message, created_at) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            if (ticketId != null && ticketId > 0) {
                ps.setLong(1, ticketId);
            } else {
                ps.setNull(1, Types.INTEGER);
            }
            ps.setString(2, ticketCode);
            ps.setString(3, sourceComponent);
            ps.setString(4, eventType);
            ps.setString(5, message);
            ps.setString(6, now.format(SupportTicket.ISO_FORMATTER));
            ps.executeUpdate();
            long id = 0;
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    id = keys.getLong(1);
                }
            }
            return new TicketLog(id, ticketId, ticketCode, sourceComponent, eventType, message, now);
        } catch (SQLException e) {
            throw new RuntimeException("Log kaydedilemedi: " + e.getMessage(), e);
        }
    }

    public List<TicketLog> findRecent(int limit) {
        List<TicketLog> logs = new ArrayList<>();
        String sql = "SELECT * FROM ticket_logs ORDER BY id DESC LIMIT ?";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    logs.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Loglar okunamadi: " + e.getMessage(), e);
        }
        return logs;
    }

    public List<TicketLog> findByTicketCode(String ticketCode) {
        List<TicketLog> logs = new ArrayList<>();
        String sql = "SELECT * FROM ticket_logs WHERE UPPER(ticket_code) = UPPER(?) ORDER BY id ASC";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, ticketCode);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    logs.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Talep loglari okunamadi: " + e.getMessage(), e);
        }
        return logs;
    }

    private TicketLog mapRow(ResultSet rs) throws SQLException {
        long tId = rs.getLong("ticket_id");
        Long ticketId = rs.wasNull() ? null : tId;
        return new TicketLog(
                rs.getLong("id"),
                ticketId,
                rs.getString("ticket_code"),
                rs.getString("source_component"),
                rs.getString("event_type"),
                rs.getString("message"),
                LocalDateTime.parse(rs.getString("created_at"), SupportTicket.ISO_FORMATTER)
        );
    }
}
