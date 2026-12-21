package com.campus.service.core.model;

/**
 * Yedek parça kullanımında maliyet onay durumlarını temsil eden enum (Encapsulation &amp; Type Safety).
 *
 * <p><b>İş Kuralı:</b> 1.000 TL ve üzeri yedek parçalarda {@code JuniorTech} tek başına onay veremez;
 * talep {@link #PENDING_APPROVAL} durumuna alınır ve {@code SeniorTech} onayıyla {@link #APPROVED} olur.</p>
 */
public enum ApprovalStatus {
    NONE("Onay Gerekmiyor"),
    PENDING_APPROVAL("Maliyet Onayı Bekliyor"),
    APPROVED("Onaylandı");

    private final String displayName;

    ApprovalStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
