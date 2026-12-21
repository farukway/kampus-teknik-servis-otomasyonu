package com.campus.service.core.repository;

import com.campus.service.core.model.ApprovalStatus;
import com.campus.service.core.model.HardwareIssue;
import com.campus.service.core.model.SoftwareIssue;
import com.campus.service.core.model.SupportTicket;
import com.campus.service.core.model.TicketStatus;
import com.campus.service.core.model.UrgentFacilityIssue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Arıza taleplerinin ({@link SupportTicket} alt sınıfları) SQL {@code tickets} tablosu üzerindeki
 * kalıcılık katmanı (Polymorphic Persistence).
 *
 * <p>Okunan kayıtları {@code ticket_type} değerine göre {@link HardwareIssue}, {@link SoftwareIssue}
 * veya {@link UrgentFacilityIssue} alt sınıfına dönüştürür ve polimorfik {@code calculatePriorityScore()}
 * metoduna göre sıralar.</p>
 */
public class TicketRepository {
    private final DatabaseManager dbManager;

    public TicketRepository(DatabaseManager dbManager) {
        this.dbManager = dbManager;
    }

    public SupportTicket insert(SupportTicket ticket) {
        ticket.initializeSlaDeadline();
        String sql = "INSERT INTO tickets (" +
                "ticket_code, ticket_type, requester_name, location_or_device, description, " +
                "difficulty_level, status, assigned_technician_id, priority_score, " +
                "estimated_part_cost, under_warranty, operating_system, remote_access_allowed, " +
                "building_block, sla_minutes, asset_code, chronic_asset_bonus, " +
                "used_part_id, used_part_name, part_cost, requires_approval, approval_status, " +
                "sla_deadline, sla_breached, rating, rating_comment, created_at, updated_at" +
                ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, ticket.getTicketCode());
            ps.setString(2, ticket.getTicketType());
            ps.setString(3, ticket.getRequesterName());
            ps.setString(4, ticket.getLocationOrDevice());
            ps.setString(5, ticket.getDescription());
            ps.setInt(6, ticket.getDifficultyLevel());
            ps.setString(7, ticket.getStatus().name());
            if (ticket.getAssignedTechnicianId() != null) {
                ps.setLong(8, ticket.getAssignedTechnicianId());
            } else {
                ps.setNull(8, Types.INTEGER);
            }
            ps.setInt(9, ticket.calculatePriorityScore());

            if (ticket instanceof HardwareIssue hw) {
                ps.setDouble(10, hw.getEstimatedPartCost());
                ps.setInt(11, hw.isUnderWarranty() ? 1 : 0);
            } else {
                ps.setDouble(10, 0.0);
                ps.setInt(11, 0);
            }

            if (ticket instanceof SoftwareIssue sw) {
                ps.setString(12, sw.getOperatingSystem());
                ps.setInt(13, sw.isRemoteAccessAllowed() ? 1 : 0);
            } else {
                ps.setNull(12, Types.VARCHAR);
                ps.setInt(13, 0);
            }

            if (ticket instanceof UrgentFacilityIssue uf) {
                ps.setString(14, uf.getBuildingBlock());
                ps.setInt(15, uf.getSlaMinutes());
            } else {
                ps.setNull(14, Types.VARCHAR);
                ps.setInt(15, ticket.getDefaultSlaMinutes());
            }

            if (ticket.getAssetCode() != null) {
                ps.setString(16, ticket.getAssetCode());
            } else {
                ps.setNull(16, Types.VARCHAR);
            }
            ps.setInt(17, ticket.isChronicAssetBonus() ? 1 : 0);

            if (ticket.getUsedPartId() != null) {
                ps.setLong(18, ticket.getUsedPartId());
            } else {
                ps.setNull(18, Types.INTEGER);
            }
            ps.setString(19, ticket.getUsedPartName());
            ps.setDouble(20, ticket.getPartCost());
            ps.setInt(21, ticket.isRequiresApproval() ? 1 : 0);
            ps.setString(22, ticket.getApprovalStatus().name());

            ps.setString(23, ticket.getSlaDeadline() != null
                    ? ticket.getSlaDeadline().format(SupportTicket.ISO_FORMATTER) : null);
            ps.setInt(24, ticket.isSlaBreached() ? 1 : 0);

            if (ticket.getRating() != null) {
                ps.setInt(25, ticket.getRating());
            } else {
                ps.setNull(25, Types.INTEGER);
            }
            ps.setString(26, ticket.getRatingComment());

            ps.setString(27, ticket.getCreatedAt().format(SupportTicket.ISO_FORMATTER));
            ps.setString(28, ticket.getUpdatedAt().format(SupportTicket.ISO_FORMATTER));

            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    ticket.setId(keys.getLong(1));
                }
            }
            return ticket;
        } catch (SQLException e) {
            throw new RuntimeException("Talep kaydedilemedi: " + e.getMessage(), e);
        }
    }

    public void update(SupportTicket ticket) {
        String sql = "UPDATE tickets SET difficulty_level = ?, status = ?, assigned_technician_id = ?, " +
                "priority_score = ?, chronic_asset_bonus = ?, used_part_id = ?, used_part_name = ?, " +
                "part_cost = ?, requires_approval = ?, approval_status = ?, sla_deadline = ?, " +
                "sla_breached = ?, rating = ?, rating_comment = ?, updated_at = ? WHERE id = ?";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, ticket.getDifficultyLevel());
            ps.setString(2, ticket.getStatus().name());
            if (ticket.getAssignedTechnicianId() != null) {
                ps.setLong(3, ticket.getAssignedTechnicianId());
            } else {
                ps.setNull(3, Types.INTEGER);
            }
            ps.setInt(4, ticket.calculatePriorityScore());
            ps.setInt(5, ticket.isChronicAssetBonus() ? 1 : 0);
            if (ticket.getUsedPartId() != null) {
                ps.setLong(6, ticket.getUsedPartId());
            } else {
                ps.setNull(6, Types.INTEGER);
            }
            ps.setString(7, ticket.getUsedPartName());
            ps.setDouble(8, ticket.getPartCost());
            ps.setInt(9, ticket.isRequiresApproval() ? 1 : 0);
            ps.setString(10, ticket.getApprovalStatus().name());
            ps.setString(11, ticket.getSlaDeadline() != null
                    ? ticket.getSlaDeadline().format(SupportTicket.ISO_FORMATTER) : null);
            ps.setInt(12, ticket.isSlaBreached() ? 1 : 0);
            if (ticket.getRating() != null) {
                ps.setInt(13, ticket.getRating());
            } else {
                ps.setNull(13, Types.INTEGER);
            }
            ps.setString(14, ticket.getRatingComment());
            ps.setString(15, ticket.getUpdatedAt().format(SupportTicket.ISO_FORMATTER));
            ps.setLong(16, ticket.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Talep guncellenemedi: " + e.getMessage(), e);
        }
    }

    public List<SupportTicket> findAllSortedByPriority() {
        List<SupportTicket> tickets = new ArrayList<>();
        String sql = "SELECT * FROM tickets ORDER BY id DESC";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                tickets.add(mapRow(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Talepler okunamadi: " + e.getMessage(), e);
        }

        tickets.sort(Comparator
                .comparing((SupportTicket t) -> t.getStatus() == TicketStatus.RESOLVED ? 1 : 0)
                .thenComparing(Comparator.comparingInt(SupportTicket::calculatePriorityScore).reversed())
                .thenComparing(Comparator.comparingLong(SupportTicket::getId).reversed()));
        return tickets;
    }

    public List<SupportTicket> findActiveTickets() {
        List<SupportTicket> tickets = new ArrayList<>();
        String sql = "SELECT * FROM tickets WHERE status != 'RESOLVED'";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                tickets.add(mapRow(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Aktif talepler okunamadi: " + e.getMessage(), e);
        }
        return tickets;
    }

    public Optional<SupportTicket> findById(long id) {
        String sql = "SELECT * FROM tickets WHERE id = ?";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Talep bulunamadi: " + e.getMessage(), e);
        }
        return Optional.empty();
    }

    public Optional<SupportTicket> findByCode(String ticketCode) {
        String sql = "SELECT * FROM tickets WHERE UPPER(ticket_code) = UPPER(?)";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, ticketCode);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Talep kodu bulunamadi: " + e.getMessage(), e);
        }
        return Optional.empty();
    }

    public int count() {
        String sql = "SELECT COUNT(*) FROM tickets";
        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new RuntimeException("Talep sayisi alinamadi: " + e.getMessage(), e);
        }
    }

    private SupportTicket mapRow(ResultSet rs) throws SQLException {
        String type = rs.getString("ticket_type");
        String requester = rs.getString("requester_name");
        String location = rs.getString("location_or_device");
        String desc = rs.getString("description");
        int difficulty = rs.getInt("difficulty_level");

        SupportTicket ticket;
        if ("HARDWARE".equalsIgnoreCase(type)) {
            ticket = new HardwareIssue(
                    requester, location, desc, difficulty,
                    rs.getDouble("estimated_part_cost"),
                    rs.getInt("under_warranty") == 1
            );
        } else if ("URGENT_FACILITY".equalsIgnoreCase(type)) {
            ticket = new UrgentFacilityIssue(
                    requester, location, desc, difficulty,
                    rs.getString("building_block"),
                    rs.getInt("sla_minutes")
            );
        } else {
            ticket = new SoftwareIssue(
                    requester, location, desc, difficulty,
                    rs.getString("operating_system"),
                    rs.getInt("remote_access_allowed") == 1
            );
        }

        ticket.setId(rs.getLong("id"));
        ticket.setTicketCode(rs.getString("ticket_code"));
        ticket.setStatus(TicketStatus.valueOf(rs.getString("status")));
        long techId = rs.getLong("assigned_technician_id");
        if (!rs.wasNull()) {
            ticket.setAssignedTechnicianId(techId);
        }

        ticket.setAssetCode(rs.getString("asset_code"));
        ticket.setChronicAssetBonus(rs.getInt("chronic_asset_bonus") == 1);

        long partId = rs.getLong("used_part_id");
        if (!rs.wasNull()) {
            ticket.setUsedPartId(partId);
        }
        ticket.setUsedPartName(rs.getString("used_part_name"));
        ticket.setPartCost(rs.getDouble("part_cost"));
        ticket.setRequiresApproval(rs.getInt("requires_approval") == 1);
        String approvalStr = rs.getString("approval_status");
        if (approvalStr != null && !approvalStr.isBlank()) {
            try {
                ticket.setApprovalStatus(ApprovalStatus.valueOf(approvalStr));
            } catch (IllegalArgumentException ignored) {
                ticket.setApprovalStatus(ApprovalStatus.NONE);
            }
        }

        LocalDateTime created = LocalDateTime.parse(rs.getString("created_at"), SupportTicket.ISO_FORMATTER);
        ticket.setCreatedAt(created);
        ticket.setUpdatedAt(LocalDateTime.parse(rs.getString("updated_at"), SupportTicket.ISO_FORMATTER));

        String deadlineStr = rs.getString("sla_deadline");
        if (deadlineStr != null && !deadlineStr.isBlank()) {
            ticket.setSlaDeadline(LocalDateTime.parse(deadlineStr, SupportTicket.ISO_FORMATTER));
        } else {
            ticket.setSlaDeadline(created.plusMinutes(ticket.getDefaultSlaMinutes()));
        }
        ticket.setSlaBreached(rs.getInt("sla_breached") == 1);

        int ratingVal = rs.getInt("rating");
        if (!rs.wasNull()) {
            ticket.setRating(ratingVal);
        }
        ticket.setRatingComment(rs.getString("rating_comment"));
        return ticket;
    }
}
