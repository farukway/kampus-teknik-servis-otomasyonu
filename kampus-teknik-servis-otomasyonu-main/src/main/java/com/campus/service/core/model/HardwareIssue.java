package com.campus.service.core.model;

import java.util.Locale;

/**
 * Fiziksel donanım arızalarını temsil eden somut talep alt sınıfı (Inheritance &amp; Polymorphism).
 *
 * <p><b>İş Kuralları:</b> Cihaz garanti kapsamındaysa efektif parça maliyeti {@code 0.00 TL} hesaplanır.
 * Garanti dışı yüksek maliyetli ({@code >= 3.000 TL}) donanım arızaları {@code SeniorTech} onayı gerektirir.
 * Varsayılan SLA hedef çözüm süresi {@code 120} dakikadır.</p>
 */
public class HardwareIssue extends SupportTicket {
    private double estimatedPartCost;
    private boolean underWarranty;

    public HardwareIssue(String requesterName, String locationOrDevice, String description,
                         int difficultyLevel, double estimatedPartCost, boolean underWarranty) {
        super(requesterName, locationOrDevice, description, difficultyLevel);
        this.estimatedPartCost = Math.max(0.0, estimatedPartCost);
        this.underWarranty = underWarranty;
    }

    public double getEstimatedPartCost() {
        return estimatedPartCost;
    }

    public void setEstimatedPartCost(double estimatedPartCost) {
        this.estimatedPartCost = Math.max(0.0, estimatedPartCost);
    }

    public boolean isUnderWarranty() {
        return underWarranty;
    }

    public void setUnderWarranty(boolean underWarranty) {
        this.underWarranty = underWarranty;
    }

    /**
     * Garanti kapsamindaysa 0.0 TL, degilse tahmini parca maliyeti doner.
     */
    public double getEffectivePartCost() {
        return underWarranty ? 0.0 : estimatedPartCost;
    }

    public boolean requiresSeniorCostApproval() {
        return !underWarranty && estimatedPartCost >= 3000.0;
    }

    @Override
    public String getTicketType() {
        return "HARDWARE";
    }

    @Override
    public int calculatePriorityScore() {
        int base = 42 + (getDifficultyLevel() * 4);
        if (!underWarranty && estimatedPartCost >= 3000.0) {
            base += 7;
        }
        return Math.min(100, base + getChronicBonusPoints());
    }

    @Override
    public int getDefaultSlaMinutes() {
        return 120;
    }

    @Override
    public String getSpecificDetails() {
        if (underWarranty) {
            return "Garanti Kapsamında • Efektif Maliyet: 0.00 TL";
        }
        return String.format(Locale.US, "Garanti Dışı • Tahmini Parça Maliyeti: %.2f TL", getEffectivePartCost());
    }
}
