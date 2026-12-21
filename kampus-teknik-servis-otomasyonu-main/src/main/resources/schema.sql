-- Kampus Teknik Servis & Ariza Takip Otomasyonu Veritabani Semasi (v2 - Gelismis Moduller)
-- Standart SQL (SQLite varsayilan; MySQL/PostgreSQL ile uyumlu yapi)

CREATE TABLE IF NOT EXISTS technicians (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    full_name VARCHAR(120) NOT NULL,
    rank_type VARCHAR(30) NOT NULL,
    specialty VARCHAR(150) NOT NULL,
    max_difficulty_limit INTEGER NOT NULL,
    active_ticket_count INTEGER NOT NULL DEFAULT 0,
    average_rating REAL NOT NULL DEFAULT 0.0,
    rating_count INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS assets (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    asset_code VARCHAR(40) NOT NULL UNIQUE,
    asset_category VARCHAR(30) NOT NULL,
    name VARCHAR(150) NOT NULL,
    location VARCHAR(150) NOT NULL,
    purchase_date VARCHAR(20) NOT NULL,
    warranty_end_date VARCHAR(20) NOT NULL,
    fault_count INTEGER NOT NULL DEFAULT 0,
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

CREATE TABLE IF NOT EXISTS spare_parts (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    part_name VARCHAR(150) NOT NULL UNIQUE,
    stock_quantity INTEGER NOT NULL DEFAULT 0,
    unit_price REAL NOT NULL DEFAULT 0.0
);

CREATE TABLE IF NOT EXISTS tickets (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    ticket_code VARCHAR(20) NOT NULL UNIQUE,
    ticket_type VARCHAR(30) NOT NULL,
    requester_name VARCHAR(120) NOT NULL,
    location_or_device VARCHAR(180) NOT NULL,
    description TEXT NOT NULL,
    difficulty_level INTEGER NOT NULL,
    status VARCHAR(30) NOT NULL,
    assigned_technician_id INTEGER,
    priority_score INTEGER NOT NULL,
    estimated_part_cost REAL DEFAULT 0.0,
    under_warranty INTEGER DEFAULT 0,
    operating_system VARCHAR(80),
    remote_access_allowed INTEGER DEFAULT 0,
    building_block VARCHAR(80),
    sla_minutes INTEGER DEFAULT 30,
    asset_code VARCHAR(40),
    chronic_asset_bonus INTEGER DEFAULT 0,
    used_part_id INTEGER,
    used_part_name VARCHAR(150),
    part_cost REAL DEFAULT 0.0,
    requires_approval INTEGER DEFAULT 0,
    approval_status VARCHAR(30) DEFAULT 'NONE',
    sla_deadline VARCHAR(40),
    sla_breached INTEGER DEFAULT 0,
    rating INTEGER,
    rating_comment TEXT,
    created_at VARCHAR(40) NOT NULL,
    updated_at VARCHAR(40) NOT NULL,
    FOREIGN KEY (assigned_technician_id) REFERENCES technicians(id),
    FOREIGN KEY (asset_code) REFERENCES assets(asset_code),
    FOREIGN KEY (used_part_id) REFERENCES spare_parts(id)
);

CREATE TABLE IF NOT EXISTS ticket_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    ticket_id INTEGER,
    ticket_code VARCHAR(20),
    source_component VARCHAR(100) NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    message TEXT NOT NULL,
    created_at VARCHAR(40) NOT NULL,
    FOREIGN KEY (ticket_id) REFERENCES tickets(id)
);

CREATE INDEX IF NOT EXISTS idx_tickets_code ON tickets(ticket_code);
CREATE INDEX IF NOT EXISTS idx_tickets_status ON tickets(status);
CREATE INDEX IF NOT EXISTS idx_tickets_asset ON tickets(asset_code);
CREATE INDEX IF NOT EXISTS idx_assets_code ON assets(asset_code);
CREATE INDEX IF NOT EXISTS idx_logs_ticket_code ON ticket_logs(ticket_code);
