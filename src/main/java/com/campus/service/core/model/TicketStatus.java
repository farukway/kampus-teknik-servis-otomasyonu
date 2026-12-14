package com.campus.service.core.model;

/**
 * Arıza talebinin yaşam döngüsü adımlarını ve mobil stepper sırasını tanımlayan enum (Encapsulation).
 *
 * <p><b>İş Akışı:</b> {@code OPEN (1)} &rarr; {@code ASSIGNED (2)} &rarr; {@code IN_PROGRESS (3)} &rarr; {@code RESOLVED (4)}.</p>
 */
public enum TicketStatus {
    OPEN("Talep Alındı", 1),
    ASSIGNED("Teknisyen Atandı", 2),
    IN_PROGRESS("Onarılıyor", 3),
    RESOLVED("Tamamlandı", 4);

    private final String displayName;
    private final int stepOrder;

    TicketStatus(String displayName, int stepOrder) {
        this.displayName = displayName;
        this.stepOrder = stepOrder;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getStepOrder() {
        return stepOrder;
    }
}
