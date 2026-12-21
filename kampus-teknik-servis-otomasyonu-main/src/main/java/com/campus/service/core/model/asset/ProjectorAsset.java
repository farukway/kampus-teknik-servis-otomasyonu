package com.campus.service.core.model.asset;

import java.time.LocalDate;

/**
 * Amfi ve derslik projeksiyon cihazlarını temsil eden somut demirbaş alt sınıfı (Inheritance &amp; Polymorphism).
 *
 * <p>Lamba kullanım saati, maksimum lamba ömrü ve çözünürlük bilgisini kapsüller; 3 ve üzeri arıza
 * kaydında {@link #isChronicFaulty()} üzerinden kronik arıza uyarısı üretir.</p>
 */
public class ProjectorAsset extends CampusAsset {
    private int lampHoursUsed;
    private int lampLifeLimit;
    private String resolution;

    public ProjectorAsset(long id, String assetCode, String name, String location,
                          LocalDate purchaseDate, LocalDate warrantyEndDate, int faultCount,
                          int lampHoursUsed, int lampLifeLimit, String resolution) {
        super(id, assetCode, name, location, purchaseDate, warrantyEndDate, faultCount);
        this.lampHoursUsed = Math.max(0, lampHoursUsed);
        this.lampLifeLimit = lampLifeLimit > 0 ? lampLifeLimit : 5000;
        this.resolution = resolution != null ? resolution : "1920x1080 Full HD";
    }

    public int getLampHoursUsed() { return lampHoursUsed; }
    public int getLampLifeLimit() { return lampLifeLimit; }
    public String getResolution() { return resolution; }

    @Override
    public String getAssetCategory() {
        return "PROJECTOR";
    }

    @Override
    public boolean isUnderWarranty() {
        return getWarrantyEndDate() != null && !LocalDate.now().isAfter(getWarrantyEndDate());
    }

    @Override
    public boolean isChronicFaulty() {
        return getFaultCount() >= 3;
    }

    @Override
    public String getTechnicalSpecs() {
        int remaining = Math.max(0, lampLifeLimit - lampHoursUsed);
        return String.format("Lamba Ömrü: %d / %d saat (Kalan: %d saat) • Çözünürlük: %s",
                lampHoursUsed, lampLifeLimit, remaining, resolution);
    }
}
