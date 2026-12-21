package com.campus.service.core.model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Tüm kampüs arıza ve teknik destek taleplerinin soyut üst sınıfı.
 *
 * <p><b>OOP Prensipleri:</b></p>
 * <ul>
 *   <li><b>Abstraction (Soyutlama):</b> Ortak talep durumunu, demirbaş bağlantısını, yedek parça onay akışını,
 *       canlı SLA hedef süresini ve öğrenci yıldız değerlendirmesini tek çatı altında toplar.</li>
 *   <li><b>Polymorphism (Çok Biçimlilik):</b> {@link #calculatePriorityScore()}, {@link #getSpecificDetails()},
 *       {@link #getTicketType()} ve {@link #getDefaultSlaMinutes()} alt sınıflarda özelleştirilir.</li>
 *   <li><b>Encapsulation (Kapsülleme):</b> Zorluk derecesini {@code 1..10} aralığında sınırlar ve durum geçişlerinde
 *       güncellenme zamanını otomatik korur.</li>
 * </ul>
 */
public abstract class SupportTicket {
    public static final DateTimeFormatter ISO_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private long id;
    private String ticketCode;
    private String requesterName;
    private String locationOrDevice;
    private String description;
    private int difficultyLevel; // 1 - 10 arasi zorluk puani
    private TicketStatus status;
    private Long assignedTechnicianId;

    // Modul 1: Demirbas & Kronik Ariza
    private String assetCode;
    private boolean chronicAssetBonus;

    // Modul 2: Yedek Parca & Maliyet Onayi
    private Long usedPartId;
    private String usedPartName;
    private double partCost;
    private boolean requiresApproval;
    private ApprovalStatus approvalStatus;

    // Modul 3: Canli SLA & Ogrenci Puanlama
    private LocalDateTime slaDeadline;
    private boolean slaBreached;
    private Integer rating;
    private String ratingComment;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    protected SupportTicket() {
        this.status = TicketStatus.OPEN;
        this.approvalStatus = ApprovalStatus.NONE;
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    protected SupportTicket(String requesterName, String locationOrDevice, String description, int difficultyLevel) {
        this();
        setRequesterName(requesterName);
        setLocationOrDevice(locationOrDevice);
        setDescription(description);
        setDifficultyLevel(difficultyLevel);
    }

    // Soyut / Polimorfik metotlar
    public abstract String getTicketType();
    public abstract int calculatePriorityScore();
    public abstract String getSpecificDetails();
    public abstract int getDefaultSlaMinutes();

    public String getSimpleClassName() {
        return getClass().getSimpleName();
    }

    public boolean isUrgentBadgeRequired() {
        return calculatePriorityScore() >= 90;
    }

    protected int getChronicBonusPoints() {
        return chronicAssetBonus ? 20 : 0;
    }

    public void initializeSlaDeadline() {
        if (this.slaDeadline == null) {
            LocalDateTime base = this.createdAt != null ? this.createdAt : LocalDateTime.now();
            this.slaDeadline = base.plusMinutes(getDefaultSlaMinutes());
        }
    }

    // Encapsulation: Getter & Setter'lar
    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getTicketCode() { return ticketCode; }
    public void setTicketCode(String ticketCode) { this.ticketCode = ticketCode; }

    public String getRequesterName() { return requesterName; }
    public void setRequesterName(String requesterName) {
        this.requesterName = requesterName != null ? requesterName.trim() : "";
    }

    public String getLocationOrDevice() { return locationOrDevice; }
    public void setLocationOrDevice(String locationOrDevice) {
        this.locationOrDevice = locationOrDevice != null ? locationOrDevice.trim() : "";
    }

    public String getDescription() { return description; }
    public void setDescription(String description) {
        this.description = description != null ? description.trim() : "";
    }

    public int getDifficultyLevel() { return difficultyLevel; }
    public void setDifficultyLevel(int difficultyLevel) {
        this.difficultyLevel = Math.max(1, Math.min(10, difficultyLevel));
    }

    public TicketStatus getStatus() { return status; }
    public void setStatus(TicketStatus status) {
        this.status = status != null ? status : TicketStatus.OPEN;
        this.updatedAt = LocalDateTime.now();
    }

    public Long getAssignedTechnicianId() { return assignedTechnicianId; }
    public void setAssignedTechnicianId(Long assignedTechnicianId) {
        this.assignedTechnicianId = assignedTechnicianId;
    }

    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) {
        this.assetCode = (assetCode != null && !assetCode.isBlank()) ? assetCode.trim().toUpperCase() : null;
    }

    public boolean isChronicAssetBonus() { return chronicAssetBonus; }
    public void setChronicAssetBonus(boolean chronicAssetBonus) { this.chronicAssetBonus = chronicAssetBonus; }

    public Long getUsedPartId() { return usedPartId; }
    public void setUsedPartId(Long usedPartId) { this.usedPartId = usedPartId; }

    public String getUsedPartName() { return usedPartName; }
    public void setUsedPartName(String usedPartName) { this.usedPartName = usedPartName; }

    public double getPartCost() { return partCost; }
    public void setPartCost(double partCost) { this.partCost = Math.max(0.0, partCost); }

    public boolean isRequiresApproval() { return requiresApproval; }
    public void setRequiresApproval(boolean requiresApproval) { this.requiresApproval = requiresApproval; }

    public ApprovalStatus getApprovalStatus() { return approvalStatus != null ? approvalStatus : ApprovalStatus.NONE; }
    public void setApprovalStatus(ApprovalStatus approvalStatus) {
        this.approvalStatus = approvalStatus != null ? approvalStatus : ApprovalStatus.NONE;
    }

    public LocalDateTime getSlaDeadline() { return slaDeadline; }
    public void setSlaDeadline(LocalDateTime slaDeadline) { this.slaDeadline = slaDeadline; }

    public boolean isSlaBreached() { return slaBreached; }
    public void setSlaBreached(boolean slaBreached) { this.slaBreached = slaBreached; }

    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }

    public String getRatingComment() { return ratingComment; }
    public void setRatingComment(String ratingComment) { this.ratingComment = ratingComment; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
