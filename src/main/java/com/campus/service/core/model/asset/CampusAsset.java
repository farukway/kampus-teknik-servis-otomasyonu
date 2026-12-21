package com.campus.service.core.model.asset;

import java.time.LocalDate;

/**
 * Kampüsteki fiziksel BT ve tesis demirbaşlarının soyut üst sınıfı.
 *
 * <p><b>OOP Prensipleri:</b></p>
 * <ul>
 *   <li><b>Abstraction (Soyutlama):</b> Tüm cihazlar için ortak kimlik, garanti ve arıza sayacı alanlarını tanımlar;
 *       kategori, garanti kontrolü, kronik arıza tespiti ve teknik künye metotlarını alt sınıflara zorunlu kılar.</li>
 *   <li><b>Encapsulation (Kapsülleme):</b> Negatif arıza sayısını engeller ve alan erişimini getter/setter ile korur.</li>
 * </ul>
 * <p><b>İş Kuralı:</b> {@link #isChronicFaulty()} {@code true} döndüğünde yeni açılan taleplere otomatik {@code +20} öncelik puanı eklenir.</p>
 */
public abstract class CampusAsset {
    private long id;
    private String assetCode; // Orn: PRJ-B204, PC-LAB1-04
    private String name;
    private String location;
    private LocalDate purchaseDate;
    private LocalDate warrantyEndDate;
    private int faultCount;

    protected CampusAsset(long id, String assetCode, String name, String location,
                          LocalDate purchaseDate, LocalDate warrantyEndDate, int faultCount) {
        this.id = id;
        this.assetCode = assetCode;
        this.name = name;
        this.location = location;
        this.purchaseDate = purchaseDate;
        this.warrantyEndDate = warrantyEndDate;
        this.faultCount = Math.max(0, faultCount);
    }

    // Zorunlu soyut metotlar
    public abstract String getAssetCategory();
    public abstract boolean isUnderWarranty();
    public abstract boolean isChronicFaulty();
    public abstract String getTechnicalSpecs();

    public String getSimpleClassName() {
        return getClass().getSimpleName();
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public LocalDate getPurchaseDate() { return purchaseDate; }
    public void setPurchaseDate(LocalDate purchaseDate) { this.purchaseDate = purchaseDate; }

    public LocalDate getWarrantyEndDate() { return warrantyEndDate; }
    public void setWarrantyEndDate(LocalDate warrantyEndDate) { this.warrantyEndDate = warrantyEndDate; }

    public int getFaultCount() { return faultCount; }
    public void setFaultCount(int faultCount) { this.faultCount = Math.max(0, faultCount); }
}
