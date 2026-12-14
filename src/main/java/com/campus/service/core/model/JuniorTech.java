package com.campus.service.core.model;

/**
 * Standart destek taleplerini karşılayan Junior Teknisyen alt sınıfı (Inheritance &amp; Polymorphism).
 *
 * <p><b>İş Kuralı:</b> Yalnızca {@code difficultyLevel <= 5} olan standart yazılım ve garanti içi / düşük maliyetli
 * donanım arızalarını üstlenebilir. {@link UrgentFacilityIssue} taleplerini ve {@code >= 1.000 TL} yedek parça
 * maliyet onaylarını tek başına üstlenemez; bu işlemler {@link SeniorTech} yetkisindedir.</p>
 */
public class JuniorTech extends Technician {
    public JuniorTech(long id, String fullName, String specialty, int maxDifficultyLimit,
                      int activeTicketCount, double averageRating, int ratingCount) {
        super(id, fullName, specialty, maxDifficultyLimit, activeTicketCount, averageRating, ratingCount);
    }

    @Override
    public boolean canHandle(SupportTicket ticket) {
        if (ticket == null) {
            return false;
        }
        if (ticket instanceof UrgentFacilityIssue) {
            return false;
        }
        if (ticket instanceof HardwareIssue hw && hw.requiresSeniorCostApproval()) {
            return false;
        }
        return ticket.getDifficultyLevel() <= getMaxDifficultyLimit();
    }

    @Override
    public String getRankTitle() {
        return "JuniorTech";
    }
}
