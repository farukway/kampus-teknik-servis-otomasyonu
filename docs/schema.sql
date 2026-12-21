-- =================================================================================
-- KAMPÜS TEKNİK SERVİS, DEMİRBAŞ & ARIZA TAKİP OTOMASYONU
-- Veritabanı Şeması ve Başlangıç Verileri (SQLite Varsayılan / Standart SQL Uyumlu)
-- =================================================================================

PRAGMA foreign_keys = ON;

-- 1. TEKNİSYENLER TABLOSU (Technician -> JuniorTech, SeniorTech)
CREATE TABLE IF NOT EXISTS technicians (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    full_name VARCHAR(120) NOT NULL,
    rank_type VARCHAR(30) NOT NULL,           -- 'JuniorTech' | 'SeniorTech'
    specialty VARCHAR(150) NOT NULL,
    max_difficulty_limit INTEGER NOT NULL,    -- JuniorTech: 5, SeniorTech: 10
    active_ticket_count INTEGER NOT NULL DEFAULT 0,
    average_rating REAL NOT NULL DEFAULT 0.0, -- 1..5 yıldız ortalaması
    rating_count INTEGER NOT NULL DEFAULT 0
);

-- 2. KAMPÜS DEMİRBAŞLARI TABLOSU (CampusAsset -> ProjectorAsset, LabComputerAsset, NetworkAsset)
CREATE TABLE IF NOT EXISTS assets (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    asset_code VARCHAR(40) NOT NULL UNIQUE,   -- Örn: 'PRJ-B204', 'PC-LAB1-04'
    asset_category VARCHAR(30) NOT NULL,      -- 'PROJECTOR' | 'LAB_COMPUTER' | 'NETWORK'
    name VARCHAR(150) NOT NULL,
    location VARCHAR(150) NOT NULL,
    purchase_date VARCHAR(20) NOT NULL,
    warranty_end_date VARCHAR(20) NOT NULL,
    fault_count INTEGER NOT NULL DEFAULT 0,   -- >= 3 ise isChronicFaulty() = true (+20 öncelik)
    lamp_hours_used INTEGER DEFAULT 0,
    lamp_life_limit INTEGER DEFAULT 5000,
    resolution VARCHAR(60),
    cpu_spec VARCHAR(80),
    ram_spec VARCHAR(60),
    operating_system VARCHAR(80),
    port_count INTEGER DEFAULT 0,
    ip_address VARCHAR(50),
    device_role VARCHAR(80)
);

-- 3. DEPO YEDEK PARÇA ENVANTERİ TABLOSU (SparePart)
CREATE TABLE IF NOT EXISTS spare_parts (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    part_name VARCHAR(150) NOT NULL UNIQUE,
    stock_quantity INTEGER NOT NULL DEFAULT 0,
    unit_price REAL NOT NULL DEFAULT 0.0      -- >= 1000.0 TL ise JuniorTech için SeniorTech onayı zorunlu
);

-- 4. ARIZA VE DESTEK TALEPLERİ TABLOSU (SupportTicket -> HardwareIssue, SoftwareIssue, UrgentFacilityIssue)
CREATE TABLE IF NOT EXISTS tickets (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    ticket_code VARCHAR(20) NOT NULL UNIQUE,  -- Örn: 'ARZ-1042'
    ticket_type VARCHAR(30) NOT NULL,         -- 'HARDWARE' | 'SOFTWARE' | 'URGENT_FACILITY'
    requester_name VARCHAR(120) NOT NULL,
    location_or_device VARCHAR(180) NOT NULL,
    description TEXT NOT NULL,
    difficulty_level INTEGER NOT NULL,        -- 1..10
    status VARCHAR(30) NOT NULL,              -- 'OPEN' | 'ASSIGNED' | 'IN_PROGRESS' | 'RESOLVED'
    assigned_technician_id INTEGER,
    priority_score INTEGER NOT NULL,
    estimated_part_cost REAL DEFAULT 0.0,
    under_warranty INTEGER DEFAULT 0,
    operating_system VARCHAR(80),
    remote_access_allowed INTEGER DEFAULT 0,
    building_block VARCHAR(80),
    sla_minutes INTEGER DEFAULT 30,
    asset_code VARCHAR(40),
    chronic_asset_bonus INTEGER DEFAULT 0,    -- Kronik cihaz ise 1 (+20 öncelik puanı)
    used_part_id INTEGER,
    used_part_name VARCHAR(150),
    part_cost REAL DEFAULT 0.0,
    requires_approval INTEGER DEFAULT 0,
    approval_status VARCHAR(30) DEFAULT 'NONE', -- 'NONE' | 'PENDING_APPROVAL' | 'APPROVED'
    sla_deadline VARCHAR(40),
    sla_breached INTEGER DEFAULT 0,
    rating INTEGER,                           -- Çözüm sonrası 1..5 öğrenci değerlendirmesi
    rating_comment TEXT,
    created_at VARCHAR(40) NOT NULL,
    updated_at VARCHAR(40) NOT NULL,
    FOREIGN KEY (assigned_technician_id) REFERENCES technicians(id),
    FOREIGN KEY (asset_code) REFERENCES assets(asset_code),
    FOREIGN KEY (used_part_id) REFERENCES spare_parts(id)
);

-- 5. OOP TASARIM DESENİ VE DENETİM GÜNLÜĞÜ TABLOSU (DatabaseAuditObserver -> TicketLog)
CREATE TABLE IF NOT EXISTS ticket_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    ticket_id INTEGER,
    ticket_code VARCHAR(20),
    source_component VARCHAR(100) NOT NULL,   -- Örn: 'ChainOfResponsibility', 'LiveDashboardObserver'
    event_type VARCHAR(50) NOT NULL,          -- Örn: 'TICKET_CREATED', 'CHAIN_STEP', 'SLA_BREACHED'
    message TEXT NOT NULL,
    created_at VARCHAR(40) NOT NULL,
    FOREIGN KEY (ticket_id) REFERENCES tickets(id)
);

-- İNDEKSLER
CREATE INDEX IF NOT EXISTS idx_tickets_code ON tickets(ticket_code);
CREATE INDEX IF NOT EXISTS idx_tickets_status ON tickets(status);
CREATE INDEX IF NOT EXISTS idx_tickets_asset ON tickets(asset_code);
CREATE INDEX IF NOT EXISTS idx_assets_code ON assets(asset_code);
CREATE INDEX IF NOT EXISTS idx_logs_ticket_code ON ticket_logs(ticket_code);

-- =================================================================================
-- ÖRNEK BAŞLANGIÇ VERİLERİ (SEED DATA)
-- =================================================================================

-- Başlangıç Teknisyen Kadrosu
INSERT INTO technicians (full_name, rank_type, specialty, max_difficulty_limit, active_ticket_count, average_rating, rating_count) VALUES
    ('Ahmet Yılmaz', 'JuniorTech', 'Yazılım & Temel Donanım Desteği', 5, 1, 0.0, 0),
    ('Zeynep Kaya',  'SeniorTech', 'İleri Donanım & Acil Tesis Sistemleri', 10, 1, 0.0, 0);

-- Başlangıç Kampüs Demirbaşları (PRJ-B204 kronik arızalı: fault_count = 3)
INSERT INTO assets (asset_code, asset_category, name, location, purchase_date, warranty_end_date, fault_count, lamp_hours_used, lamp_life_limit, resolution, cpu_spec, ram_spec, operating_system, port_count, ip_address, device_role) VALUES
    ('PRJ-B204',   'PROJECTOR',    'Epson EB-2250U Amfi Projeksiyon', 'Mühendislik B-204',              '2023-06-15', '2025-06-15', 3, 4780, 5000, '1920x1200 WUXGA', NULL, NULL, NULL, 0, NULL, NULL),
    ('PC-LAB1-04', 'LAB_COMPUTER', 'Dell OptiPlex 7010 Lab PC',       'Kütüphane Lab-1',                '2025-09-01', '2028-09-01', 1, 0, 0, NULL, 'Intel Core i7-13700', '16 GB DDR5', 'Windows 11 Pro', 0, NULL, NULL),
    ('NET-SW-02',  'NETWORK',      'Cisco Catalyst 2960-X Switch',    'Mühendislik B Blok 2. Kat Kabin','2025-11-10', '2028-11-10', 0, 0, 0, NULL, NULL, NULL, NULL, 24, '10.10.20.2', 'Kat Dağıtım Switch (L2)'),
    ('PC-LAB3-01', 'LAB_COMPUTER', 'HP Z2 G9 İş İstasyonu',           'Bilgisayar Lab-3',               '2024-10-01', '2027-10-01', 2, 0, 0, NULL, 'AMD Ryzen 7 Pro', '32 GB DDR5', 'Ubuntu 24.04 LTS', 0, NULL, NULL);

-- Başlangıç Depo Yedek Parça Stokları
INSERT INTO spare_parts (part_name, stock_quantity, unit_price) VALUES
    ('HDMI Kablo (3m Altın Uçlu)',    12,  150.0),
    ('Projeksiyon Lambası (Orijinal)', 3, 2400.0),
    ('SSD 512GB NVMe M.2',             5, 1850.0),
    ('Termal Macun (Profesyonel)',    20,   90.0),
    ('Klima Gazı / Sıcaklık Sensörü',  2, 1500.0);

-- Örnek Başlangıç Arıza Talepleri
INSERT INTO tickets (
    ticket_code, ticket_type, requester_name, location_or_device, description,
    difficulty_level, status, assigned_technician_id, priority_score,
    operating_system, remote_access_allowed, building_block, sla_minutes,
    asset_code, chronic_asset_bonus, approval_status, sla_deadline, sla_breached,
    created_at, updated_at
) VALUES
    ('ARZ-1001', 'SOFTWARE', 'Elif Demir', 'Kütüphane Lab-1 • Dell OptiPlex 7010 Lab PC',
     'MATLAB ve Python ortamı lisans doğrulaması hatası veriyor, derse hazırlık yapılamıyor.',
     3, 'ASSIGNED', 1, 49, 'Windows 11', 1, NULL, 60,
     'PC-LAB1-04', 0, 'NONE', '2026-12-14T22:30:00', 0,
     '2026-12-14T21:30:00', '2026-12-14T21:30:00'),
    ('ARZ-1002', 'URGENT_FACILITY', 'Dr. Murat Aydın', 'Mühendislik B-204 • Epson EB-2250U Amfi Projeksiyon',
     'Amfi projeksiyon cihazı lamba arızası ve kürsü elektrik hattında kesinti oluştu, ders devam edemiyor.',
     9, 'ASSIGNED', 2, 100, NULL, 0, 'Mühendislik B Blok', 30,
     'PRJ-B204', 1, 'NONE', '2026-12-14T22:00:00', 0,
     '2026-12-14T21:30:00', '2026-12-14T21:30:00');

-- Örnek Sorumluluk Zinciri & Observer Denetim Kayıtları
INSERT INTO ticket_logs (ticket_id, ticket_code, source_component, event_type, message, created_at) VALUES
    (1, 'ARZ-1001', 'SoftwareIssue',         'TICKET_CREATED',      'Yeni SoftwareIssue oluşturuldu: Kütüphane Lab-1 • Dell OptiPlex 7010 Lab PC (Elif Demir) [Öncelik: 49, SLA: 60 dk]', '2026-12-14T21:30:00'),
    (1, 'ARZ-1001', 'ChainOfResponsibility', 'CHAIN_STEP',          'JuniorTechHandler: Uygunluk doğrulandı (Zorluk: 3 <= Limit: 5) -> Ahmet Yılmaz (JuniorTech) atandı.',                '2026-12-14T21:30:00'),
    (2, 'ARZ-1002', 'ProjectorAsset',        'CHRONIC_ASSET_ALERT', 'KRONİK ARIZA UYARISI [PRJ-B204 - Epson EB-2250U Amfi Projeksiyon]: Toplam 4 arıza kaydı! Öncelik skoru +20 puan artırıldı (Yeni Skor: 100).', '2026-12-14T21:30:00'),
    (2, 'ARZ-1002', 'ChainOfResponsibility', 'CHAIN_STEP',          'JuniorTechHandler: Reddetti (Acil Tesis/SLA talebi Junior yetkisini aşıyor) -> SeniorTechHandler halkasına devrediliyor.', '2026-12-14T21:30:00'),
    (2, 'ARZ-1002', 'ChainOfResponsibility', 'CHAIN_STEP',          'SeniorTechHandler: Üst düzey yetki onaylandı (Zorluk: 9, Tür: UrgentFacilityIssue) -> Zeynep Kaya (SeniorTech) atandı.',  '2026-12-14T21:30:00');
