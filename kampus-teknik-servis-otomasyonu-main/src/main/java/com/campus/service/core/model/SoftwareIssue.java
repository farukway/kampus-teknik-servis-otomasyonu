package com.campus.service.core.model;

/**
 * Yazılım, işletim sistemi ve lisans destek taleplerini temsil eden somut alt sınıf (Inheritance &amp; Polymorphism).
 *
 * <p><b>İş Kuralları:</b> Kullanıcı uzaktan erişim izni verdiyse ({@code remoteAccessAllowed == true}) hızlı müdahale
 * kapsamında öncelik skoru {@code +12} puan artırılır. Varsayılan SLA hedef süresi {@code 60} dakikadır.</p>
 */
public class SoftwareIssue extends SupportTicket {
    private String operatingSystem;
    private boolean remoteAccessAllowed;

    public SoftwareIssue(String requesterName, String locationOrDevice, String description,
                         int difficultyLevel, String operatingSystem, boolean remoteAccessAllowed) {
        super(requesterName, locationOrDevice, description, difficultyLevel);
        this.operatingSystem = (operatingSystem != null && !operatingSystem.isBlank())
                ? operatingSystem.trim() : "Windows 11";
        this.remoteAccessAllowed = remoteAccessAllowed;
    }

    public String getOperatingSystem() {
        return operatingSystem;
    }

    public void setOperatingSystem(String operatingSystem) {
        this.operatingSystem = operatingSystem;
    }

    public boolean isRemoteAccessAllowed() {
        return remoteAccessAllowed;
    }

    public void setRemoteAccessAllowed(boolean remoteAccessAllowed) {
        this.remoteAccessAllowed = remoteAccessAllowed;
    }

    @Override
    public String getTicketType() {
        return "SOFTWARE";
    }

    @Override
    public int calculatePriorityScore() {
        int score = 25 + (getDifficultyLevel() * 4) + (remoteAccessAllowed ? 12 : 0) + getChronicBonusPoints();
        return Math.min(100, score);
    }

    @Override
    public int getDefaultSlaMinutes() {
        return 60;
    }

    @Override
    public String getSpecificDetails() {
        String remoteLabel = remoteAccessAllowed ? "Uzaktan Erişim: İzinli (Hızlı Müdahale)" : "Uzaktan Erişim: Kapalı";
        return "İşletim Sistemi: " + operatingSystem + " • " + remoteLabel;
    }
}
