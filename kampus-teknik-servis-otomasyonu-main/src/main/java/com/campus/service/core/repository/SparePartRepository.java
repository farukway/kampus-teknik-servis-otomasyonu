package com.campus.service.core.repository;

import com.campus.service.core.model.SparePart;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Yedek parça envanterinin ({@link SparePart}) SQL {@code spare_parts} tablosu üzerindeki
 * veri erişim ve atomik stok düşüm katmanı (Encapsulation &amp; Data Integrity).
 */
public class SparePartRepository {
    private final DatabaseManager dbManager;

    public SparePartRepository(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    public List<SparePart> findAll() {
        List<SparePart> list = new ArrayList<>();
        String sql = "SELECT id, part_name, stock_quantity, unit_price FROM spare_parts ORDER BY id ASC";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Yedek parcalar okunamadi: " + e.getMessage(), e);
        }
        return list;
    }

    public Optional<SparePart> findById(long id) {
        String sql = "SELECT id, part_name, stock_quantity, unit_price FROM spare_parts WHERE id = ?";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Yedek parca bulunamadi: " + e.getMessage(), e);
        }
        return Optional.empty();
    }

    public long insert(String partName, int stockQuantity, double unitPrice) {
        String sql = "INSERT INTO spare_parts (part_name, stock_quantity, unit_price) VALUES (?, ?, ?)";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, partName);
            ps.setInt(2, stockQuantity);
            ps.setDouble(3, unitPrice);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Yedek parca eklenemedi: " + e.getMessage(), e);
        }
        return -1;
    }

    public boolean decrementStock(long partId) {
        String sql = "UPDATE spare_parts SET stock_quantity = stock_quantity - 1 WHERE id = ? AND stock_quantity > 0";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, partId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Stok dusulemedi: " + e.getMessage(), e);
        }
    }

    public int count() {
        String sql = "SELECT COUNT(*) FROM spare_parts";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new RuntimeException("Yedek parca sayisi alinamadi: " + e.getMessage(), e);
        }
    }

    private SparePart mapRow(ResultSet rs) throws SQLException {
        return new SparePart(
                rs.getLong("id"),
                rs.getString("part_name"),
                rs.getInt("stock_quantity"),
                rs.getDouble("unit_price")
        );
    }
}
