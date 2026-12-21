package com.campus.service.core.repository;

import com.campus.service.core.model.JuniorTech;
import com.campus.service.core.model.SeniorTech;
import com.campus.service.core.model.Technician;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Teknisyen hiyerarşisinin ({@link JuniorTech} ve {@link SeniorTech}) SQL {@code technicians}
 * tablosu üzerindeki veri erişim ve canlı yıldız ortalaması hesaplama katmanı.
 */
public class TechnicianRepository {
    private final DatabaseManager dbManager;

    public TechnicianRepository(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    public List<Technician> findAll() {
        List<Technician> list = new ArrayList<>();
        String sql = "SELECT id, full_name, rank_type, specialty, max_difficulty_limit, active_ticket_count, " +
                     "average_rating, rating_count FROM technicians ORDER BY id ASC";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Teknisyenler okunamadi: " + e.getMessage(), e);
        }
        return list;
    }

    public List<Technician> findByRank(String rankType) {
        List<Technician> list = new ArrayList<>();
        String sql = "SELECT id, full_name, rank_type, specialty, max_difficulty_limit, active_ticket_count, " +
                     "average_rating, rating_count FROM technicians WHERE rank_type = ? " +
                     "ORDER BY active_ticket_count ASC, id ASC";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, rankType);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Teknisyen sorgusu basarisiz: " + e.getMessage(), e);
        }
        return list;
    }

    public Optional<Technician> findById(long id) {
        String sql = "SELECT id, full_name, rank_type, specialty, max_difficulty_limit, active_ticket_count, " +
                     "average_rating, rating_count FROM technicians WHERE id = ?";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Teknisyen bulunamadi: " + e.getMessage(), e);
        }
        return Optional.empty();
    }

    public long insert(String fullName, String rankType, String specialty, int maxDifficultyLimit) {
        String sql = "INSERT INTO technicians (full_name, rank_type, specialty, max_difficulty_limit, active_ticket_count, average_rating, rating_count) " +
                     "VALUES (?, ?, ?, ?, 0, 0.0, 0)";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, fullName);
            ps.setString(2, rankType);
            ps.setString(3, specialty);
            ps.setInt(4, maxDifficultyLimit);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Teknisyen eklenemedi: " + e.getMessage(), e);
        }
        return -1;
    }

    public void adjustActiveTicketCount(long technicianId, int delta) {
        String sql = "UPDATE technicians SET active_ticket_count = MAX(0, active_ticket_count + ?) WHERE id = ?";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, delta);
            ps.setLong(2, technicianId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Teknisyen aktif is sayisi guncellenemedi: " + e.getMessage(), e);
        }
    }

    public void recalculateRating(long technicianId) {
        String sql = "UPDATE technicians SET " +
                "average_rating = COALESCE((SELECT ROUND(AVG(rating), 2) FROM tickets WHERE assigned_technician_id = ? AND rating IS NOT NULL), 0.0), " +
                "rating_count = (SELECT COUNT(*) FROM tickets WHERE assigned_technician_id = ? AND rating IS NOT NULL) " +
                "WHERE id = ?";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, technicianId);
            ps.setLong(2, technicianId);
            ps.setLong(3, technicianId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Teknisyen ortalama puani hesaplanamadi: " + e.getMessage(), e);
        }
    }

    public int count() {
        String sql = "SELECT COUNT(*) FROM technicians";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new RuntimeException("Teknisyen sayisi alinamadi: " + e.getMessage(), e);
        }
    }

    private Technician mapRow(ResultSet rs) throws SQLException {
        long id = rs.getLong("id");
        String fullName = rs.getString("full_name");
        String rankType = rs.getString("rank_type");
        String specialty = rs.getString("specialty");
        int limit = rs.getInt("max_difficulty_limit");
        int active = rs.getInt("active_ticket_count");
        double avgRating = rs.getDouble("average_rating");
        int ratingCount = rs.getInt("rating_count");

        if ("SeniorTech".equalsIgnoreCase(rankType)) {
            return new SeniorTech(id, fullName, specialty, limit, active, avgRating, ratingCount);
        }
        return new JuniorTech(id, fullName, specialty, limit, active, avgRating, ratingCount);
    }
}
