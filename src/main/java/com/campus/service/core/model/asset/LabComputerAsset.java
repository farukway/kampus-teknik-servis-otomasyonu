package com.campus.service.core.model.asset;

import java.time.LocalDate;

/**
 * Laboratuvar bilgisayarlarını ve iş istasyonlarını temsil eden somut demirbaş alt sınıfı (Inheritance &amp; Polymorphism).
 *
 * <p>İşlemci (CPU), bellek (RAM) ve işletim sistemi (OS) özelliklerini tutar; teknik künye ve garanti
 * sorgularını çok biçimli (polymorphic) olarak yanıtlar.</p>
 */
public class LabComputerAsset extends CampusAsset {
    private String cpuSpec;
    private String ramSpec;
    private String operatingSystem;

    public LabComputerAsset(long id, String assetCode, String name, String location,
                            LocalDate purchaseDate, LocalDate warrantyEndDate, int faultCount,
                            String cpuSpec, String ramSpec, String operatingSystem) {
        super(id, assetCode, name, location, purchaseDate, warrantyEndDate, faultCount);
        this.cpuSpec = cpuSpec != null ? cpuSpec : "Intel Core i7";
        this.ramSpec = ramSpec != null ? ramSpec : "16 GB DDR4";
        this.operatingSystem = operatingSystem != null ? operatingSystem : "Windows 11";
    }

    public String getCpuSpec() { return cpuSpec; }
    public String getRamSpec() { return ramSpec; }
    public String getOperatingSystem() { return operatingSystem; }

    @Override
    public String getAssetCategory() {
        return "LAB_COMPUTER";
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
        return String.format("CPU: %s • RAM: %s • OS: %s", cpuSpec, ramSpec, operatingSystem);
    }
}
