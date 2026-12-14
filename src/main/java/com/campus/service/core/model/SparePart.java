package com.campus.service.core.model;

/**
 * Teknik servis deposundaki yedek parça varlığını temsil eden domain sınıfı (Encapsulation).
 *
 * <p><b>İş Kuralı:</b> Birim fiyatı {@code 1.000 TL} ve üzerinde olan parçalar ({@link #requiresSeniorApproval()})
 * {@code JuniorTech} tarafından doğrudan düşülemez; {@code SeniorTech} maliyet onayına tabi tutulur.</p>
 */
public class SparePart {
    private long id;
    private String partName;
    private int stockQuantity;
    private double unitPrice;

    public SparePart(long id, String partName, int stockQuantity, double unitPrice) {
        this.id = id;
        this.partName = partName;
        this.stockQuantity = Math.max(0, stockQuantity);
        this.unitPrice = Math.max(0.0, unitPrice);
    }

    public boolean requiresSeniorApproval() {
        return unitPrice >= 1000.0;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getPartName() { return partName; }
    public void setPartName(String partName) { this.partName = partName; }

    public int getStockQuantity() { return stockQuantity; }
    public void setStockQuantity(int stockQuantity) { this.stockQuantity = Math.max(0, stockQuantity); }

    public double getUnitPrice() { return unitPrice; }
    public void setUnitPrice(double unitPrice) { this.unitPrice = Math.max(0.0, unitPrice); }
}
