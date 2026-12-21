package com.campus.service.core.model;

/**
 * Derslik, amfi veya tesis altyapısındaki kritik kesintileri temsil eden somut alt sınıf (Inheritance &amp; Polymorphism).
 *
 * <p><b>İş Kuralları:</b> {@link #calculatePriorityScore()} her zaman {@code 90+} puan döndürür, panoda kırmızı
 * {@code ACİL / SLA} rozeti alır, Triage katmanında zorluk derecesi otomatik {@code >= 9} seviyesine çekilerek
 * doğrudan {@code SeniorTech}'e yönlendirilir. Varsayılan SLA süresi {@code 30} dakikadır.</p>
 */
public class UrgentFacilityIssue extends SupportTicket {
    private String buildingBlock;
    private int slaMinutes;

    public UrgentFacilityIssue(String requesterName, String locationOrDevice, String description,
                               int difficultyLevel, String buildingBlock, int slaMinutes) {
        super(requesterName, locationOrDevice, description, difficultyLevel);
        this.buildingBlock = (buildingBlock != null && !buildingBlock.isBlank())
                ? buildingBlock.trim() : "Merkez Blok";
        this.slaMinutes = slaMinutes > 0 ? slaMinutes : 30;
    }

    public String getBuildingBlock() {
        return buildingBlock;
    }

    public void setBuildingBlock(String buildingBlock) {
        this.buildingBlock = buildingBlock;
    }

    public int getSlaMinutes() {
        return slaMinutes;
    }

    public void setSlaMinutes(int slaMinutes) {
        this.slaMinutes = slaMinutes > 0 ? slaMinutes : 30;
    }

    @Override
    public String getTicketType() {
        return "URGENT_FACILITY";
    }

    @Override
    public int calculatePriorityScore() {
        int slaBonus = slaMinutes <= 30 ? 5 : (slaMinutes <= 60 ? 2 : 0);
        int difficultyBonus = Math.max(0, getDifficultyLevel() - 5);
        return Math.min(100, 90 + difficultyBonus + slaBonus + getChronicBonusPoints());
    }

    @Override
    public int getDefaultSlaMinutes() {
        return slaMinutes > 0 ? slaMinutes : 30;
    }

    @Override
    public String getSpecificDetails() {
        return "Bina Bloğu: " + buildingBlock + " • Hedef SLA: " + slaMinutes + " dk";
    }
}
