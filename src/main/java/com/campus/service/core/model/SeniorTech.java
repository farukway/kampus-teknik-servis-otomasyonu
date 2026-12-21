package com.campus.service.core.model;

/**
 * Karmaşık ve kritik arızaları üstlenen Kıdemli (Senior) Teknisyen alt sınıfı (Inheritance &amp; Polymorphism).
 *
 * <p><b>İş Kuralı:</b> Zorluk seviyesi {@code 6..10} arası talepleri, tüm {@link UrgentFacilityIssue} (Acil Tesis/SLA)
 * kayıtlarını ve {@code 1.000 TL+} yedek parça maliyet onaylarını sonuçlandırma yetkisine sahiptir.</p>
 */
public class SeniorTech extends Technician {
    public SeniorTech(long id, String fullName, String specialty, int maxDifficultyLimit,
                      int activeTicketCount, double averageRating, int ratingCount) {
        super(id, fullName, specialty, maxDifficultyLimit, activeTicketCount, averageRating, ratingCount);
    }

    @Override
    public boolean canHandle(SupportTicket ticket) {
        if (ticket == null) {
            return false;
        }
        if (ticket instanceof UrgentFacilityIssue) {
            return true;
        }
        return ticket.getDifficultyLevel() <= getMaxDifficultyLimit();
    }

    @Override
    public String getRankTitle() {
        return "SeniorTech";
    }
}
