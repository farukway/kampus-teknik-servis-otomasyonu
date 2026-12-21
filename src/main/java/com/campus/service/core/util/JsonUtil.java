package com.campus.service.core.util;

import com.campus.service.core.model.HardwareIssue;
import com.campus.service.core.model.SoftwareIssue;
import com.campus.service.core.model.SparePart;
import com.campus.service.core.model.SupportTicket;
import com.campus.service.core.model.Technician;
import com.campus.service.core.model.TicketLog;
import com.campus.service.core.model.UrgentFacilityIssue;
import com.campus.service.core.model.asset.CampusAsset;
import com.campus.service.core.model.asset.LabComputerAsset;
import com.campus.service.core.model.asset.NetworkAsset;
import com.campus.service.core.model.asset.ProjectorAsset;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Polimorfik domain nesnelerini ({@link SupportTicket}, {@link Technician}, {@link CampusAsset},
 * {@link SparePart}, {@link TicketLog}) REST ve SSE yanıtları için zenginleştirilmiş JSON DTO
 * haritalarına dönüştüren yardımcı sınıf.
 */
public final class JsonUtil {
    public static final Gson GSON = new GsonBuilder().serializeNulls().create();

    private JsonUtil() {}

    public static Map<String, Object> toTicketDto(SupportTicket ticket, Technician assignedTech) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", ticket.getId());
        map.put("ticketCode", ticket.getTicketCode());
        map.put("ticketType", ticket.getTicketType());
        map.put("ticketClass", ticket.getSimpleClassName());
        map.put("requesterName", ticket.getRequesterName());
        map.put("locationOrDevice", ticket.getLocationOrDevice());
        map.put("description", ticket.getDescription());
        map.put("difficultyLevel", ticket.getDifficultyLevel());
        map.put("status", ticket.getStatus().name());
        map.put("statusLabel", ticket.getStatus().getDisplayName());
        map.put("stepOrder", ticket.getStatus().getStepOrder());
        map.put("priorityScore", ticket.calculatePriorityScore());
        map.put("urgentBadge", ticket.isUrgentBadgeRequired());
        map.put("specificDetails", ticket.getSpecificDetails());
        map.put("assignedTechnicianId", ticket.getAssignedTechnicianId());
        map.put("assignedTechnicianName", assignedTech != null ? assignedTech.getFullName() : "Atanmadı");
        map.put("assignedTechnicianRank", assignedTech != null ? assignedTech.getRankTitle() : "-");
        map.put("assignedTechnicianSpecialty", assignedTech != null ? assignedTech.getSpecialty() : "-");

        // Modul 1: Demirbas & Kronik Ariza
        map.put("assetCode", ticket.getAssetCode());
        map.put("chronicAssetBonus", ticket.isChronicAssetBonus());

        // Modul 2: Yedek Parca & Maliyet Onayi
        map.put("usedPartId", ticket.getUsedPartId());
        map.put("usedPartName", ticket.getUsedPartName());
        map.put("partCost", ticket.getPartCost());
        map.put("requiresApproval", ticket.isRequiresApproval());
        map.put("approvalStatus", ticket.getApprovalStatus().name());
        map.put("approvalStatusLabel", ticket.getApprovalStatus().getDisplayName());

        // Modul 3: Canli SLA & Ogrenci Puanlama
        map.put("defaultSlaMinutes", ticket.getDefaultSlaMinutes());
        map.put("slaDeadline", ticket.getSlaDeadline() != null
                ? ticket.getSlaDeadline().format(SupportTicket.ISO_FORMATTER) : null);
        long remainingSeconds = 0;
        if (ticket.getSlaDeadline() != null) {
            remainingSeconds = Duration.between(LocalDateTime.now(), ticket.getSlaDeadline()).getSeconds();
        }
        map.put("slaRemainingSeconds", remainingSeconds);
        map.put("slaBreached", ticket.isSlaBreached() || (remainingSeconds <= 0 && ticket.getStatus().getStepOrder() < 4));
        map.put("rating", ticket.getRating());
        map.put("ratingComment", ticket.getRatingComment());

        if (ticket instanceof HardwareIssue hw) {
            map.put("estimatedPartCost", hw.getEstimatedPartCost());
            map.put("effectivePartCost", hw.getEffectivePartCost());
            map.put("underWarranty", hw.isUnderWarranty());
        } else if (ticket instanceof SoftwareIssue sw) {
            map.put("operatingSystem", sw.getOperatingSystem());
            map.put("remoteAccessAllowed", sw.isRemoteAccessAllowed());
        } else if (ticket instanceof UrgentFacilityIssue uf) {
            map.put("buildingBlock", uf.getBuildingBlock());
            map.put("slaMinutes", uf.getSlaMinutes());
        }

        map.put("createdAt", ticket.getCreatedAt().format(SupportTicket.ISO_FORMATTER));
        map.put("updatedAt", ticket.getUpdatedAt().format(SupportTicket.ISO_FORMATTER));
        return map;
    }

    public static Map<String, Object> toTechnicianDto(Technician tech) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", tech.getId());
        map.put("fullName", tech.getFullName());
        map.put("rankTitle", tech.getRankTitle());
        map.put("className", tech.getSimpleClassName());
        map.put("specialty", tech.getSpecialty());
        map.put("maxDifficultyLimit", tech.getMaxDifficultyLimit());
        map.put("activeTicketCount", tech.getActiveTicketCount());
        map.put("averageRating", tech.getAverageRating());
        map.put("ratingCount", tech.getRatingCount());
        return map;
    }

    public static Map<String, Object> toAssetDto(CampusAsset asset, String baseMobileUrl) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", asset.getId());
        map.put("assetCode", asset.getAssetCode());
        map.put("assetCategory", asset.getAssetCategory());
        map.put("className", asset.getSimpleClassName());
        map.put("name", asset.getName());
        map.put("location", asset.getLocation());
        map.put("purchaseDate", asset.getPurchaseDate().toString());
        map.put("warrantyEndDate", asset.getWarrantyEndDate().toString());
        map.put("underWarranty", asset.isUnderWarranty());
        map.put("faultCount", asset.getFaultCount());
        map.put("chronicFaulty", asset.isChronicFaulty());
        map.put("technicalSpecs", asset.getTechnicalSpecs());
        map.put("deviceUrl", baseMobileUrl + "/device/" + asset.getAssetCode());
        map.put("qrImageUrl", "/api/assets/" + asset.getAssetCode() + "/qr");

        if (asset instanceof ProjectorAsset prj) {
            map.put("lampHoursUsed", prj.getLampHoursUsed());
            map.put("lampLifeLimit", prj.getLampLifeLimit());
            map.put("resolution", prj.getResolution());
        } else if (asset instanceof LabComputerAsset pc) {
            map.put("cpuSpec", pc.getCpuSpec());
            map.put("ramSpec", pc.getRamSpec());
            map.put("operatingSystem", pc.getOperatingSystem());
        } else if (asset instanceof NetworkAsset net) {
            map.put("portCount", net.getPortCount());
            map.put("ipAddress", net.getIpAddress());
            map.put("deviceRole", net.getDeviceRole());
        }
        return map;
    }

    public static Map<String, Object> toSparePartDto(SparePart part) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", part.getId());
        map.put("partName", part.getPartName());
        map.put("stockQuantity", part.getStockQuantity());
        map.put("unitPrice", part.getUnitPrice());
        map.put("requiresSeniorApproval", part.requiresSeniorApproval());
        return map;
    }

    public static Map<String, Object> toLogDto(TicketLog log) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", log.getId());
        map.put("ticketId", log.getTicketId());
        map.put("ticketCode", log.getTicketCode());
        map.put("sourceComponent", log.getSourceComponent());
        map.put("eventType", log.getEventType());
        map.put("message", log.getMessage());
        map.put("createdAt", log.getCreatedAt().format(SupportTicket.ISO_FORMATTER));
        return map;
    }
}
