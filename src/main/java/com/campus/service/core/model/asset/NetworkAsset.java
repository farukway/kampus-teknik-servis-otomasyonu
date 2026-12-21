package com.campus.service.core.model.asset;

import java.time.LocalDate;

/**
 * Kampüs ağ anahtarları (Switch) ve erişim noktalarını temsil eden somut demirbaş alt sınıfı (Inheritance &amp; Polymorphism).
 *
 * <p>Port sayısı, yönetim IP adresi ve ağ rolü bilgilerini kapsüller; {@link #getTechnicalSpecs()} metodunu
 * ağ donanımına özgü biçimde ezer (override).</p>
 */
public class NetworkAsset extends CampusAsset {
    private int portCount;
    private String ipAddress;
    private String deviceRole;

    public NetworkAsset(long id, String assetCode, String name, String location,
                        LocalDate purchaseDate, LocalDate warrantyEndDate, int faultCount,
                        int portCount, String ipAddress, String deviceRole) {
        super(id, assetCode, name, location, purchaseDate, warrantyEndDate, faultCount);
        this.portCount = portCount > 0 ? portCount : 24;
        this.ipAddress = ipAddress != null ? ipAddress : "10.10.0.1";
        this.deviceRole = deviceRole != null ? deviceRole : "L2 Switch";
    }

    public int getPortCount() { return portCount; }
    public String getIpAddress() { return ipAddress; }
    public String getDeviceRole() { return deviceRole; }

    @Override
    public String getAssetCategory() {
        return "NETWORK";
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
        return String.format("Rol: %s • %d Port • Yönetim IP: %s", deviceRole, portCount, ipAddress);
    }
}
