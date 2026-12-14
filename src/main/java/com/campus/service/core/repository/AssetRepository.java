package com.campus.service.core.repository;

import com.campus.service.core.model.asset.CampusAsset;
import com.campus.service.core.model.asset.LabComputerAsset;
import com.campus.service.core.model.asset.NetworkAsset;
import com.campus.service.core.model.asset.ProjectorAsset;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Kampüs demirbaşlarının ({@link CampusAsset} hiyerarşisi) SQL {@code assets} tablosu üzerindeki
 * veri erişim katmanı (Repository &amp; Polymorphic Factory Mapping).
 *
 * <p>Veritabanındaki {@code asset_category} sütununa göre uygun alt sınıf nesnesini
 * ({@link ProjectorAsset}, {@link LabComputerAsset}, {@link NetworkAsset}) çok biçimli olarak üretir.</p>
 */
public class AssetRepository {
    private final DatabaseManager dbManager;

    public AssetRepository(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    public List<CampusAsset> findAll() {
        List<CampusAsset> list = new ArrayList<>();
        String sql = "SELECT * FROM assets ORDER BY fault_count DESC, asset_code ASC";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapRow(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Demirbaslar okunamadi: " + e.getMessage(), e);
        }
        return list;
    }

    public Optional<CampusAsset> findByCode(String assetCode) {
        if (assetCode == null || assetCode.isBlank()) {
            return Optional.empty();
        }
        String sql = "SELECT * FROM assets WHERE UPPER(asset_code) = UPPER(?)";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, assetCode.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Demirbas bulunamadi: " + e.getMessage(), e);
        }
        return Optional.empty();
    }

    public void incrementFaultCount(String assetCode) {
        String sql = "UPDATE assets SET fault_count = fault_count + 1 WHERE UPPER(asset_code) = UPPER(?)";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, assetCode.trim());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Demirbas ariza sayisi artirilamadi: " + e.getMessage(), e);
        }
    }

    public long insert(CampusAsset asset) {
        String sql = "INSERT INTO assets (" +
                "asset_code, asset_category, name, location, purchase_date, warranty_end_date, fault_count, " +
                "lamp_hours_used, lamp_life_limit, resolution, cpu_spec, ram_spec, operating_system, " +
                "port_count, ip_address, device_role" +
                ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, asset.getAssetCode());
            ps.setString(2, asset.getAssetCategory());
            ps.setString(3, asset.getName());
            ps.setString(4, asset.getLocation());
            ps.setString(5, asset.getPurchaseDate().toString());
            ps.setString(6, asset.getWarrantyEndDate().toString());
            ps.setInt(7, asset.getFaultCount());

            if (asset instanceof ProjectorAsset prj) {
                ps.setInt(8, prj.getLampHoursUsed());
                ps.setInt(9, prj.getLampLifeLimit());
                ps.setString(10, prj.getResolution());
            } else {
                ps.setInt(8, 0);
                ps.setInt(9, 0);
                ps.setString(10, null);
            }

            if (asset instanceof LabComputerAsset pc) {
                ps.setString(11, pc.getCpuSpec());
                ps.setString(12, pc.getRamSpec());
                ps.setString(13, pc.getOperatingSystem());
            } else {
                ps.setString(11, null);
                ps.setString(12, null);
                ps.setString(13, null);
            }

            if (asset instanceof NetworkAsset net) {
                ps.setInt(14, net.getPortCount());
                ps.setString(15, net.getIpAddress());
                ps.setString(16, net.getDeviceRole());
            } else {
                ps.setInt(14, 0);
                ps.setString(15, null);
                ps.setString(16, null);
            }

            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    long id = keys.getLong(1);
                    asset.setId(id);
                    return id;
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Demirbas eklenemedi: " + e.getMessage(), e);
        }
        return -1;
    }

    public int count() {
        String sql = "SELECT COUNT(*) FROM assets";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new RuntimeException("Demirbas sayisi alinamadi: " + e.getMessage(), e);
        }
    }

    private CampusAsset mapRow(ResultSet rs) throws SQLException {
        long id = rs.getLong("id");
        String code = rs.getString("asset_code");
        String category = rs.getString("asset_category");
        String name = rs.getString("name");
        String location = rs.getString("location");
        LocalDate purchase = LocalDate.parse(rs.getString("purchase_date"));
        LocalDate warrantyEnd = LocalDate.parse(rs.getString("warranty_end_date"));
        int faultCount = rs.getInt("fault_count");

        if ("PROJECTOR".equalsIgnoreCase(category)) {
            return new ProjectorAsset(
                    id, code, name, location, purchase, warrantyEnd, faultCount,
                    rs.getInt("lamp_hours_used"),
                    rs.getInt("lamp_life_limit"),
                    rs.getString("resolution")
            );
        } else if ("NETWORK".equalsIgnoreCase(category)) {
            return new NetworkAsset(
                    id, code, name, location, purchase, warrantyEnd, faultCount,
                    rs.getInt("port_count"),
                    rs.getString("ip_address"),
                    rs.getString("device_role")
            );
        }
        return new LabComputerAsset(
                id, code, name, location, purchase, warrantyEnd, faultCount,
                rs.getString("cpu_spec"),
                rs.getString("ram_spec"),
                rs.getString("operating_system")
        );
    }
}
