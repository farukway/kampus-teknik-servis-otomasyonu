package com.campus.service.core.service;

import com.campus.service.core.model.ApprovalStatus;
import com.campus.service.core.model.HardwareIssue;
import com.campus.service.core.model.JuniorTech;
import com.campus.service.core.model.SoftwareIssue;
import com.campus.service.core.model.SparePart;
import com.campus.service.core.model.SupportTicket;
import com.campus.service.core.model.Technician;
import com.campus.service.core.model.TicketLog;
import com.campus.service.core.model.TicketStatus;
import com.campus.service.core.model.UrgentFacilityIssue;
import com.campus.service.core.model.asset.CampusAsset;
import com.campus.service.core.model.asset.LabComputerAsset;
import com.campus.service.core.model.asset.NetworkAsset;
import com.campus.service.core.model.asset.ProjectorAsset;
import com.campus.service.core.pattern.chain.TicketHandler;
import com.campus.service.core.pattern.observer.TicketSubject;
import com.campus.service.core.repository.AssetRepository;
import com.campus.service.core.repository.SparePartRepository;
import com.campus.service.core.repository.TechnicianRepository;
import com.campus.service.core.repository.TicketLogRepository;
import com.campus.service.core.repository.TicketRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Is mantigi orkestrasyon servisi.
 * Chain of Responsibility, Observer, Demirbas/Kronik Ariza, Yedek Parca Onay, Canli SLA ve Puanlama akislarini yonetir.
 */
public class TicketService {
    private final TicketRepository ticketRepository;
    private final TechnicianRepository technicianRepository;
    private final TicketLogRepository logRepository;
    private final AssetRepository assetRepository;
    private final SparePartRepository sparePartRepository;
    private final TicketHandler handlerChain;
    private final TicketSubject ticketSubject;

    public TicketService(TicketRepository ticketRepository,
                         TechnicianRepository technicianRepository,
                         TicketLogRepository logRepository,
                         AssetRepository assetRepository,
                         SparePartRepository sparePartRepository,
                         TicketHandler handlerChain,
                         TicketSubject ticketSubject) {
        this.ticketRepository = ticketRepository;
        this.technicianRepository = technicianRepository;
        this.logRepository = logRepository;
        this.assetRepository = assetRepository;
        this.sparePartRepository = sparePartRepository;
        this.handlerChain = handlerChain;
        this.ticketSubject = ticketSubject;
    }

    public void seedInitialDataIfEmpty() {
        if (technicianRepository.count() == 0) {
            technicianRepository.insert("Ahmet Yılmaz", "JuniorTech", "Yazılım & Temel Donanım Desteği", 5);
            technicianRepository.insert("Zeynep Kaya", "SeniorTech", "İleri Donanım & Acil Tesis Sistemleri", 10);
        }

        if (assetRepository.count() == 0) {
            // Biri kronik arizali (3 gecmis ariza) olacak sekilde 4 ornek kampus cihazi
            assetRepository.insert(new ProjectorAsset(
                    0, "PRJ-B204", "Epson EB-2250U Amfi Projeksiyon", "Mühendislik B-204",
                    LocalDate.now().minusYears(3), LocalDate.now().minusMonths(6), 3,
                    4780, 5000, "1920x1200 WUXGA"
            ));
            assetRepository.insert(new LabComputerAsset(
                    0, "PC-LAB1-04", "Dell OptiPlex 7010 Lab PC", "Kütüphane Lab-1",
                    LocalDate.now().minusYears(1), LocalDate.now().plusYears(2), 1,
                    "Intel Core i7-13700", "16 GB DDR5", "Windows 11 Pro"
            ));
            assetRepository.insert(new NetworkAsset(
                    0, "NET-SW-02", "Cisco Catalyst 2960-X Switch", "Mühendislik B Blok 2. Kat Kabin",
                    LocalDate.now().minusMonths(10), LocalDate.now().plusYears(3), 0,
                    24, "10.10.20.2", "Kat Dağıtım Switch (L2)"
            ));
            assetRepository.insert(new LabComputerAsset(
                    0, "PC-LAB3-01", "HP Z2 G9 İş İstasyonu", "Bilgisayar Lab-3",
                    LocalDate.now().minusYears(2), LocalDate.now().plusMonths(10), 2,
                    "AMD Ryzen 7 Pro", "32 GB DDR5", "Ubuntu 24.04 LTS"
            ));
        }

        if (sparePartRepository.count() == 0) {
            sparePartRepository.insert("HDMI Kablo (3m Altın Uçlu)", 12, 150.0);
            sparePartRepository.insert("Projeksiyon Lambası (Orijinal)", 3, 2400.0);
            sparePartRepository.insert("SSD 512GB NVMe M.2", 5, 1850.0);
            sparePartRepository.insert("Termal Macun (Profesyonel)", 20, 90.0);
            sparePartRepository.insert("Klima Gazı / Sıcaklık Sensörü", 2, 1500.0);
        }

        if (ticketRepository.count() == 0) {
            SoftwareIssue sample1 = new SoftwareIssue(
                    "Elif Demir",
                    "Kütüphane Lab-1 • Dell OptiPlex 7010 Lab PC",
                    "MATLAB ve Python ortamı lisans doğrulaması hatası veriyor, derse hazırlık yapılamıyor.",
                    3,
                    "Windows 11",
                    true
            );
            sample1.setAssetCode("PC-LAB1-04");
            createTicket(sample1);

            UrgentFacilityIssue sample2 = new UrgentFacilityIssue(
                    "Dr. Murat Aydın",
                    "Mühendislik B-204 • Epson EB-2250U Amfi Projeksiyon",
                    "Amfi projeksiyon cihazı lamba arızası ve kürsü elektrik hattında kesinti oluştu, ders devam edemiyor.",
                    8,
                    "Mühendislik B Blok",
                    30
            );
            sample2.setAssetCode("PRJ-B204");
            createTicket(sample2);

            // 3. Ornek: JuniorTech'e atanan ve 2.400 TL Projeksiyon Lambasi eklenmis PENDING_APPROVAL kaydi
            HardwareIssue sample3 = new HardwareIssue(
                    "Selin Karaca",
                    "Mühendislik B-204 • Epson EB-2250U Amfi Projeksiyon",
                    "Projeksiyon görüntüsü karardı ve lamba ömrü uyarısı veriyor, orijinal lamba değişimi gerekiyor.",
                    4,
                    0.0,
                    false
            );
            sample3.setAssetCode("PRJ-B204");
            CreateTicketResult created3 = createTicket(sample3);

            sparePartRepository.findAll().stream()
                    .filter(p -> p.getUnitPrice() >= 1000.0 && p.getPartName().toLowerCase(Locale.ROOT).contains("projeksiyon"))
                    .findFirst()
                    .or(() -> sparePartRepository.findAll().stream().filter(SparePart::requiresSeniorApproval).findFirst())
                    .ifPresent(lampPart -> requestSparePart(created3.ticket().getId(), lampPart.getId()));
        }
    }

    public CreateTicketResult createTicket(SupportTicket ticket) {
        ticket.setTicketCode(generateUniqueTicketCode());
        ticket.setStatus(TicketStatus.OPEN);
        ticket.initializeSlaDeadline();

        // Modul 1: Demirbas (CampusAsset) kontrolu ve kronik ariza tespiti
        CampusAsset linkedAsset = null;
        if (ticket.getAssetCode() != null && !ticket.getAssetCode().isBlank()) {
            Optional<CampusAsset> optAsset = assetRepository.findByCode(ticket.getAssetCode());
            if (optAsset.isPresent()) {
                linkedAsset = optAsset.get();
                boolean wasChronic = linkedAsset.isChronicFaulty();
                assetRepository.incrementFaultCount(linkedAsset.getAssetCode());
                linkedAsset.setFaultCount(linkedAsset.getFaultCount() + 1);
                if (wasChronic || linkedAsset.isChronicFaulty()) {
                    ticket.setChronicAssetBonus(true);
                }
            }
        }

        // 1) Ilk kaydi OPEN durumunda veritabanina ekle
        ticketRepository.insert(ticket);
        ticketSubject.notifyObservers(
                ticket,
                "TICKET_CREATED",
                ticket.getSimpleClassName(),
                String.format("Yeni %s oluşturuldu: %s (%s) [Öncelik: %d, SLA: %d dk]",
                        ticket.getSimpleClassName(), ticket.getLocationOrDevice(),
                        ticket.getRequesterName(), ticket.calculatePriorityScore(), ticket.getDefaultSlaMinutes())
        );

        if (linkedAsset != null && ticket.isChronicAssetBonus()) {
            ticketSubject.notifyObservers(
                    ticket,
                    "CHRONIC_ASSET_ALERT",
                    linkedAsset.getSimpleClassName(),
                    String.format("KRONİK ARIZA UYARISI [%s - %s]: Toplam %d arıza kaydı! Öncelik skoru +20 puan artırıldı (Yeni Skor: %d).",
                            linkedAsset.getAssetCode(), linkedAsset.getName(),
                            linkedAsset.getFaultCount(), ticket.calculatePriorityScore())
            );
        }

        // 2) Chain of Responsibility zincirini calistir
        List<String> chainTrace = new ArrayList<>();
        Technician assigned = handlerChain.assignTicketWithTrace(ticket, chainTrace);

        // Fallback: zincir teknisyen bulamazsa (veya DB'de teknisyen yoksa) en az yüklü uygun teknisyene ata
        if (assigned == null) {
            List<Technician> all = technicianRepository.findAll();
            for (Technician t : all) {
                if (t.canHandle(ticket) && (assigned == null || t.getActiveTicketCount() < assigned.getActiveTicketCount())) {
                    assigned = t;
                }
            }
            if (assigned == null && !all.isEmpty()) {
                assigned = all.get(all.size() - 1);
            }
            chainTrace.add(assigned != null
                    ? "FallbackHandler: Zincir atama yapamadı -> " + assigned.getFullName() + " (" + assigned.getRankTitle() + ") atandı."
                    : "FallbackHandler: Sistemde teknisyen bulunamadı, talep OPEN bırakıldı.");
        }

        for (String step : chainTrace) {
            ticketSubject.notifyObservers(ticket, "CHAIN_STEP", "ChainOfResponsibility", step);
        }

        // 3) Atama sonucunu kaydet ve Observer'lari tetikle
        if (assigned != null) {
            ticket.setAssignedTechnicianId(assigned.getId());
            ticket.setStatus(TicketStatus.ASSIGNED);
            ticketRepository.update(ticket);
            technicianRepository.adjustActiveTicketCount(assigned.getId(), 1);

            ticketSubject.notifyObservers(
                    ticket,
                    "STATUS_ASSIGNED",
                    assigned.getRankTitle(),
                    String.format("Teknisyen Atandı: %s (%s) • %s",
                            assigned.getFullName(), assigned.getRankTitle(), ticket.getSpecificDetails())
            );
        } else {
            ticketRepository.update(ticket);
        }

        return new CreateTicketResult(ticket, assigned, chainTrace, linkedAsset);
    }

    public Optional<SupportTicket> updateStatus(long ticketId, TicketStatus newStatus) {
        Optional<SupportTicket> opt = ticketRepository.findById(ticketId);
        if (opt.isEmpty()) {
            return Optional.empty();
        }
        SupportTicket ticket = opt.get();
        TicketStatus previous = ticket.getStatus();
        if (previous == newStatus) {
            return Optional.of(ticket);
        }

        ticket.setStatus(newStatus);
        ticketRepository.update(ticket);

        if (previous != TicketStatus.RESOLVED && newStatus == TicketStatus.RESOLVED
                && ticket.getAssignedTechnicianId() != null) {
            technicianRepository.adjustActiveTicketCount(ticket.getAssignedTechnicianId(), -1);
        } else if (previous == TicketStatus.RESOLVED && newStatus != TicketStatus.RESOLVED
                && ticket.getAssignedTechnicianId() != null) {
            technicianRepository.adjustActiveTicketCount(ticket.getAssignedTechnicianId(), 1);
        }

        String techLabel = "Teknik Ekip";
        if (ticket.getAssignedTechnicianId() != null) {
            Technician tech = technicianRepository.findById(ticket.getAssignedTechnicianId()).orElse(null);
            if (tech != null) {
                techLabel = tech.getFullName() + " (" + tech.getRankTitle() + ")";
            }
        }

        String msg = String.format("Durum güncellendi: %s -> %s [%s]",
                previous.getDisplayName(), newStatus.getDisplayName(), techLabel);

        ticketSubject.notifyObservers(ticket, "STATUS_" + newStatus.name(), "LiveDashboardObserver", msg);
        return Optional.of(ticket);
    }

    public Optional<SupportTicket> escalateToSenior(long ticketId) {
        Optional<SupportTicket> opt = ticketRepository.findById(ticketId);
        if (opt.isEmpty()) {
            return Optional.empty();
        }
        SupportTicket ticket = opt.get();
        List<Technician> seniors = technicianRepository.findByRank("SeniorTech");
        if (seniors.isEmpty()) {
            return Optional.of(ticket);
        }

        Technician senior = seniors.get(0);
        Long oldTechId = ticket.getAssignedTechnicianId();
        if (oldTechId != null && oldTechId.equals(senior.getId())) {
            return Optional.of(ticket);
        }

        if (oldTechId != null && ticket.getStatus() != TicketStatus.RESOLVED) {
            technicianRepository.adjustActiveTicketCount(oldTechId, -1);
        }
        if (ticket.getDifficultyLevel() < 7) {
            ticket.setDifficultyLevel(7);
        }
        ticket.setAssignedTechnicianId(senior.getId());
        if (ticket.getStatus() == TicketStatus.OPEN) {
            ticket.setStatus(TicketStatus.ASSIGNED);
        }
        ticketRepository.update(ticket);
        if (ticket.getStatus() != TicketStatus.RESOLVED) {
            technicianRepository.adjustActiveTicketCount(senior.getId(), 1);
        }

        ticketSubject.notifyObservers(
                ticket,
                "ESCALATED_SENIOR",
                "SeniorTechHandler",
                String.format("Talep Senior Teknisyene yükseltildi: %s (SeniorTech) • Yeni Zorluk: %d, Öncelik: %d",
                        senior.getFullName(), ticket.getDifficultyLevel(), ticket.calculatePriorityScore())
        );

        return Optional.of(ticket);
    }

    /**
     * Modul 2: Yedek Parca Kullanimi ve 1.000 TL uzeri JuniorTech maliyet onay zinciri.
     */
    public SupportTicket requestSparePart(long ticketId, long partId) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new IllegalArgumentException("Talep bulunamadı: " + ticketId));
        SparePart part = sparePartRepository.findById(partId)
                .orElseThrow(() -> new IllegalArgumentException("Yedek parça bulunamadı: " + partId));

        if (part.getStockQuantity() <= 0) {
            throw new IllegalArgumentException("Seçilen parça depoda kalmadı: " + part.getPartName());
        }

        Technician assignedTech = ticket.getAssignedTechnicianId() != null
                ? technicianRepository.findById(ticket.getAssignedTechnicianId()).orElse(null)
                : null;
        boolean isJunior = assignedTech instanceof JuniorTech;

        ticket.setUsedPartId(part.getId());
        ticket.setUsedPartName(part.getPartName());
        ticket.setPartCost(part.getUnitPrice());
        ticket.setUpdatedAt(LocalDateTime.now());

        if (part.getUnitPrice() >= 1000.0 && isJunior) {
            // 1.000 TL ve uzeri parca + JuniorTech -> Senior Onayi Bekliyor
            ticket.setRequiresApproval(true);
            ticket.setApprovalStatus(ApprovalStatus.PENDING_APPROVAL);
            ticketRepository.update(ticket);

            ticketSubject.notifyObservers(
                    ticket,
                    "COST_APPROVAL_REQUIRED",
                    "JuniorTechHandler -> SeniorTechHandler",
                    String.format(Locale.US,
                            "1000 TL üzeri parça nedeniyle Senior onayı bekleniyor: %s (%s) %.2f TL tutarındaki '%s' parçasını talep etti.",
                            assignedTech.getFullName(), assignedTech.getRankTitle(), part.getUnitPrice(), part.getPartName())
            );
        } else {
            // 1.000 TL alti veya SeniorTech -> Stoktan otomatik 1 adet dus ve onayla
            if (!sparePartRepository.decrementStock(part.getId())) {
                throw new IllegalArgumentException("Stok düşülemedi: " + part.getPartName());
            }
            ticket.setRequiresApproval(false);
            ticket.setApprovalStatus(ApprovalStatus.APPROVED);
            if (ticket.getStatus() == TicketStatus.ASSIGNED || ticket.getStatus() == TicketStatus.OPEN) {
                ticket.setStatus(TicketStatus.IN_PROGRESS);
            }
            ticketRepository.update(ticket);

            String actor = assignedTech != null ? assignedTech.getRankTitle() : "SparePartService";
            ticketSubject.notifyObservers(
                    ticket,
                    "PART_USED",
                    actor,
                    String.format(Locale.US,
                            "Yedek Parça Kullanıldı: '%s' (%.2f TL) stoktan 1 adet düşüldü (Kalan Stok: %d).",
                            part.getPartName(), part.getUnitPrice(), Math.max(0, part.getStockQuantity() - 1))
            );
        }
        return ticket;
    }

    /**
     * Modul 2: SeniorTech panodan bekleyen parca maliyetini onaylar ve stogu duser.
     */
    public SupportTicket approveSparePart(long ticketId) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new IllegalArgumentException("Talep bulunamadı: " + ticketId));

        if (ticket.getApprovalStatus() != ApprovalStatus.PENDING_APPROVAL || ticket.getUsedPartId() == null) {
            throw new IllegalArgumentException("Bu talepte onay bekleyen bir yedek parça yok.");
        }

        SparePart part = sparePartRepository.findById(ticket.getUsedPartId())
                .orElseThrow(() -> new IllegalArgumentException("Yedek parça bulunamadı."));

        if (!sparePartRepository.decrementStock(part.getId())) {
            throw new IllegalArgumentException("Stok yetersiz: " + part.getPartName());
        }

        ticket.setApprovalStatus(ApprovalStatus.APPROVED);
        ticket.setRequiresApproval(false);
        if (ticket.getStatus() == TicketStatus.OPEN || ticket.getStatus() == TicketStatus.ASSIGNED) {
            ticket.setStatus(TicketStatus.IN_PROGRESS);
        }
        ticket.setUpdatedAt(LocalDateTime.now());
        ticketRepository.update(ticket);

        ticketSubject.notifyObservers(
                ticket,
                "PART_APPROVED",
                "SeniorTechHandler",
                String.format(Locale.US,
                        "SeniorTech Maliyeti Onayladı! '%s' (%.2f TL) stoktan 1 adet düşüldü (Kalan: %d) ve onarım devam ediyor.",
                        part.getPartName(), part.getUnitPrice(), Math.max(0, part.getStockQuantity() - 1))
        );
        return ticket;
    }

    /**
     * Modul 3: Arka planda periyodik SLA suresi kontrolu.
     */
    public void checkSlaBreaches() {
        LocalDateTime now = LocalDateTime.now();
        for (SupportTicket ticket : ticketRepository.findActiveTickets()) {
            if (!ticket.isSlaBreached() && ticket.getSlaDeadline() != null && now.isAfter(ticket.getSlaDeadline())) {
                ticket.setSlaBreached(true);
                ticket.setUpdatedAt(now);
                ticketRepository.update(ticket);
                ticketSubject.notifyObservers(
                        ticket,
                        "SLA_BREACHED",
                        "SlaMonitorObserver",
                        String.format("SLA SÜRESİ AŞILDI! %s (%s) hedef çözüm süresini (%d dk) aştı!",
                                ticket.getTicketCode(), ticket.getLocationOrDevice(), ticket.getDefaultSlaMinutes())
                );
            }
        }
    }

    /**
     * Modul 3: Demo icin SLA suresini aninda dolmus sayar ve Observer'i tetikler.
     */
    public SupportTicket forceExpireSla(long ticketId) {
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new IllegalArgumentException("Talep bulunamadı: " + ticketId));
        ticket.setSlaDeadline(LocalDateTime.now().minusMinutes(1));
        ticket.setSlaBreached(true);
        ticket.setUpdatedAt(LocalDateTime.now());
        ticketRepository.update(ticket);

        ticketSubject.notifyObservers(
                ticket,
                "SLA_BREACHED",
                "SlaMonitorObserver",
                String.format("SLA SÜRESİ AŞILDI! (Demo Testi) %s için hedef çözüm süresi doldu, acil müdahale gerekiyor!",
                        ticket.getTicketCode())
        );
        return ticket;
    }

    /**
     * Modul 3: Ogrenci 1-5 yildiz puanlama ve Teknisyen Performans Karnesi guncellemesi.
     */
    public SupportTicket rateTicket(long ticketId, int rating, String comment) {
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Puan 1 ile 5 arasında olmalıdır.");
        }
        SupportTicket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new IllegalArgumentException("Talep bulunamadı: " + ticketId));
        if (ticket.getStatus() != TicketStatus.RESOLVED) {
            throw new IllegalArgumentException("Yalnızca tamamlanan (RESOLVED) talepler puanlanabilir.");
        }

        ticket.setRating(rating);
        ticket.setRatingComment(comment != null ? comment.trim() : "");
        ticket.setUpdatedAt(LocalDateTime.now());
        ticketRepository.update(ticket);

        String techName = "Teknik Ekip";
        double newAvg = rating;
        if (ticket.getAssignedTechnicianId() != null) {
            technicianRepository.recalculateRating(ticket.getAssignedTechnicianId());
            Technician tech = technicianRepository.findById(ticket.getAssignedTechnicianId()).orElse(null);
            if (tech != null) {
                techName = tech.getFullName();
                newAvg = tech.getAverageRating();
            }
        }

        ticketSubject.notifyObservers(
                ticket,
                "TICKET_RATED",
                "LiveDashboardObserver",
                String.format(Locale.US,
                        "Öğrenci Değerlendirmesi: %s için %d/5 ⭐ verildi (%s yeni ortalama: %.2f ⭐)%s",
                        ticket.getTicketCode(), rating, techName, newAvg,
                        (ticket.getRatingComment() != null && !ticket.getRatingComment().isBlank())
                                ? " — \"" + ticket.getRatingComment() + "\"" : "")
        );
        return ticket;
    }

    public List<SupportTicket> getAllTicketsSorted() {
        return ticketRepository.findAllSortedByPriority();
    }

    public Optional<SupportTicket> findTicketByIdOrCode(String idOrCode) {
        if (idOrCode == null || idOrCode.isBlank()) {
            return Optional.empty();
        }
        String trimmed = idOrCode.trim();
        if (trimmed.matches("\\d+")) {
            return ticketRepository.findById(Long.parseLong(trimmed));
        }
        return ticketRepository.findByCode(trimmed);
    }

    public Map<Long, Technician> getTechnicianMap() {
        Map<Long, Technician> map = new HashMap<>();
        for (Technician t : technicianRepository.findAll()) {
            map.put(t.getId(), t);
        }
        return map;
    }

    public List<Technician> getAllTechnicians() {
        return technicianRepository.findAll();
    }

    public List<CampusAsset> getAllAssets() {
        return assetRepository.findAll();
    }

    public Optional<CampusAsset> findAssetByCode(String assetCode) {
        return assetRepository.findByCode(assetCode);
    }

    public List<SparePart> getAllSpareParts() {
        return sparePartRepository.findAll();
    }

    public List<TicketLog> getRecentLogs(int limit) {
        return logRepository.findRecent(limit);
    }

    public List<TicketLog> getLogsForTicket(String ticketCode) {
        return logRepository.findByTicketCode(ticketCode);
    }

    private String generateUniqueTicketCode() {
        for (int i = 0; i < 20; i++) {
            int num = ThreadLocalRandom.current().nextInt(1000, 9999);
            String code = "ARZ-" + num;
            if (ticketRepository.findByCode(code).isEmpty()) {
                return code;
            }
        }
        return "ARZ-" + (System.currentTimeMillis() % 100000);
    }

    public record CreateTicketResult(SupportTicket ticket, Technician assignedTechnician,
                                     List<String> chainTrace, CampusAsset linkedAsset) {}
}
