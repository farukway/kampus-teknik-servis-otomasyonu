# 🛠️ Kampüs Teknik Servis, Demirbaş & Arıza Takip Otomasyonuu

> **Nesne Yönelimli Programlama (OOP) Dönem Projesi** — Java 17, Kalıcı İlişkisel SQL (SQLite JDBC / MySQL Uyumlu), Gömülü HTTP Sunucusu (`0.0.0.0:8080`), Gerçek Zamanlı SSE (Server-Sent Events) ve Modern Mobil/Masaüstü Web Arayüzü.

Bu proje; üniversite kampüsündeki öğrenci ve personelin telefonlarından **QR kodlu demirbaş künyesi** seçerek arıza bildirebildiği, taleplerin **Chain of Responsibility (Sorumluluk Zinciri)** tasarım deseniyle zorluk, aciliyet ve maliyet kurallarına göre otomatik olarak uygun teknisyene (`JuniorTech` veya `SeniorTech`) yönlendirildiği, **Yedek Parça Stok & Maliyet Onayı**, **Canlı SLA Geri Sayım Sayacı** ve **Çözüm Sonrası Yıldız Puanlama** süreçlerinin **Observer (Gözlemci)** deseni üzerinden telefon ve bilgisayar ekranları arasında sayfa yenilemeye gerek kalmadan anlık senkronize edildiği tam kapsamlı bir yazılım sistemidir.

---

## 📌 İçindekiler
1. [Öne Çıkan Özellikler ve İş Akışları](#-1-öne-çıkan-özellikler-ve-iş-akışları)
2. [Nesne Yönelimli Programlama (OOP) Kurgusu](#-2-nesne-yönelimli-programlama-oop-kurgusu)
3. [Tasarım Desenleri (Design Patterns)](#-3-tasarım-desenleri-design-patterns)
4. [UML Sınıf Diyagramı (Mermaid Class Diagram)](#-4-uml-sınıf-diyagramı-mermaid-class-diagram)
5. [Veritabanı Şeması ve ER Diyagramı](#-5-veritabanı-şeması-ve-er-diyagramı)
6. [Proje Dizin Yapısı](#-6-proje-dizin-yapısı)
7. [Kurulum, Çalıştırma ve 2 Dakikalık Canlı Demo Senaryosu](#-7-kurulum-çalıştırma-ve-2-dakikalık-canlı-demo-senaryosu)
8. [Ekran Görüntüleri](#-8-ekran-görüntüleri)

---

## ✨ 1. Öne Çıkan Özellikler ve İş Akışları

* **Gerçek Zamanlı Çift Ekran Senkronizasyonu (`0.0.0.0:8080` + Yerel QR):**
  * Uygulama açılışta `java.net.NetworkInterface` ile sanal adaptörleri (WSL/VirtualBox/Docker) eleyerek gerçek Wi-Fi/LAN IP adresini tespit eder ve ZXing kütüphanesiyle **internetsiz yerel QR kod** üretir.
  * Aynı ağdaki gerçek bir telefondan SSL veya kamera izni engeline takılmadan doğrudan mobil arayüze (`/` veya `/mobile`) bağlanılır; bilgisayar ekranından (`/dashboard`) yapılan her aksiyon SSE üzerinden milisaniyeler içinde telefona yansır.
* **Modül 1 — QR Kodlu Cihaz Künyesi & Kronik Arıza Tespiti:**
  * Kampüs cihazları metin yerine kayıtlı varlıklar (`CampusAsset`: `PRJ-B204`, `PC-LAB1-04`, `NET-SW-02`, `PC-LAB3-01`) olarak izlenir ve `/device/{assetCode}` QR bağlantısıyla doğrudan açılır.
  * Cihaz seçildiğinde **Donanım Kimlik Kartı** (teknik özellikler, `Garanti Kapsamında` / `Garanti Dışı` rozeti ve geçmiş arıza sayacı) gösterilir.
  * `isChronicFaulty() == true` (3 ve üzeri arıza kaydı) olan cihazlarda kırmızı **"KRONİK ARIZA UYARISI"** bandı açılır ve yeni talebin öncelik skoru otomatik **`+20` puan** artırılır.
* **Modül 2 — Yedek Parça Stok Düşümü & Maliyet Onay Mekanizması:**
  * Teknisyenler arıza çözerken depodan (`spare_parts`) yedek parça seçebilir.
  * Parça birim fiyatı **`< 1.000 TL`** ise stok otomatik `1` adet düşer ve işlem doğrudan onaylanır (`APPROVED`).
  * Parça birim fiyatı **`≥ 1.000 TL`** ve talebe atanan personel `JuniorTech` ise; `JuniorTech` bu maliyeti tek başına onaylayamaz! Talep **`PENDING_APPROVAL` (Senior Maliyet Onayı Bekliyor)** durumuna alınır. `SeniorTech` kontrol merkezinden **"Maliyeti Onayla"** butonuna bastığında stok düşer ve onarım devam eder.
* **Modül 3 — Canlı SLA Geri Sayım Sayacı & Öğrenci Yıldız Puanlama:**
  * Her talep açıldığında polimorfik türüne göre hedef çözüm süresi (`slaDeadline`) atanır (`UrgentFacilityIssue`: **30 dk**, `SoftwareIssue`: **60 dk**, `HardwareIssue`: **120 dk**).
  * Kontrol merkezinde saniye bazlı canlı geri sayım çalışır; süre dolduğunda arka plan zamanlayıcısı veya demo test butonu `Observer` desenini tetikleyerek kartı kırmızı **"SLA SÜRESİ AŞILDI"** durumuna geçirir.
  * Talep **`RESOLVED` (Tamamlandı)** yapıldığı an öğrencinin telefonundaki 4 adımlı stepper tamamlanır ve otomatik olarak **1–5 Yıldız + Hazır Yorum Etiketleri** değerlendirme kartı açılır. Gönderilen puan SQL'e yazılır ve masaüstündeki **Teknisyen Performans Karnesi** (`Technician.averageRating`) anında güncellenir.

---

## 🧱 2. Nesne Yönelimli Programlama (OOP) Kurgusu

Tüm domain ve iş mantığı `src/main/java/com/campus/service/core/` altında **Soyutlama (Abstraction)**, **Kalıtım (Inheritance)**, **Çok Biçimlilik (Polymorphism)** ve **Kapsülleme (Encapsulation)** prensiplerine birebir uygun olarak yapılandırılmıştır.

### A. Soyutlama ve Kalıtım (Abstraction & Inheritance)
Sistemde 3 temel soyut sınıf hiyerarşisi bulunur:
1. **`SupportTicket` (Abstract Class):**
   * Alt Sınıflar: `HardwareIssue`, `SoftwareIssue`, `UrgentFacilityIssue`
2. **`Technician` (Abstract Class):**
   * Alt Sınıflar: `JuniorTech` (`maxDifficultyLimit = 5`), `SeniorTech` (`maxDifficultyLimit = 10`)
3. **`CampusAsset` (Abstract Class):**
   * Alt Sınıflar: `ProjectorAsset` (lamba saati/ömrü, çözünürlük), `LabComputerAsset` (CPU, RAM, OS), `NetworkAsset` (port sayısı, yönetim IP, cihaz rolü)

### B. Çok Biçimlilik (Polymorphism) Özeti

| Üst Sınıf / Arayüz | Polimorfik Metot | Alt Sınıflardaki Özelleştirilmiş Davranış |
| :--- | :--- | :--- |
| `SupportTicket` | `calculatePriorityScore()` | `HardwareIssue`: Baz `42 + zorluk*4` (+7 garanti dışı yüksek maliyet) + kronik bonusu (`+20`).<br>`SoftwareIssue`: Baz `25 + zorluk*4` (+12 uzaktan erişim izni) + kronik bonusu (`+20`).<br>`UrgentFacilityIssue`: Her zaman **`90–100`** aralığında en yüksek öncelik skorunu üretir. |
| `SupportTicket` | `getDefaultSlaMinutes()` | `UrgentFacilityIssue`: **30 dk** \| `SoftwareIssue`: **60 dk** \| `HardwareIssue`: **120 dk**. |
| `SupportTicket` | `getSpecificDetails()` | Garanti/efektif maliyet (`0.00 TL` veya parça tutarı), OS/uzaktan erişim veya Bina Bloğu/SLA özeti döner. |
| `Technician` | `canHandle(SupportTicket)` | `JuniorTech`: Yalnızca `zorluk <= 5`, acil olmayan ve yüksek maliyet onayı gerektirmeyen talepleri kabul eder.<br>`SeniorTech`: `6–10` arası zorlukları, tüm `UrgentFacilityIssue` kayıtlarını ve yüksek maliyetli talepleri kabul eder. |
| `CampusAsset` | `isUnderWarranty()` & `isChronicFaulty()` | Cihazın `warrantyEndDate` tarihini bugüne göre denetler; `faultCount >= 3` olduğunda kronik arıza (`true`) döndürür. |
| `CampusAsset` | `getTechnicalSpecs()` | Projeksiyon için kalan lamba saati, bilgisayar için CPU/RAM/OS, ağ cihazı için Port/IP bilgisini üretir. |

### C. Kapsülleme (Encapsulation)
* Tüm model alanları `private` erişim belirleyicisiyle korunur.
* `SupportTicket.setDifficultyLevel(int)` değeri her zaman `[1, 10]` aralığına sıkıştırır (clamping); `SparePart` ve `CampusAsset` negatif stok, negatif maliyet veya negatif arıza sayısına izin vermez.
* Maliyet onayı (`ApprovalStatus`: `NONE`, `PENDING_APPROVAL`, `APPROVED`) ve yaşam döngüsü (`TicketStatus`: `OPEN`, `ASSIGNED`, `IN_PROGRESS`, `RESOLVED`) tip güvenli `enum` yapılarıyla sınırlandırılmıştır.

---

## 🧩 3. Tasarım Desenleri (Design Patterns)

### 1. Chain of Responsibility (`com.campus.service.core.pattern.chain`)
Yeni bir arıza talebi oluşturulduğunda servis katmanı `if-else` bloklarıyla teknisyen seçmek yerine talebi `TicketHandler` zincirine bırakır:
1. **`TriageAndUrgencyHandler`:** Talebin polimorfik sınıfını analiz eder. Eğer talep `UrgentFacilityIssue` ise zorluk derecesini otomatik olarak en az `9` seviyesine yükseltir ve bir sonraki halkaya iletir.
2. **`JuniorTechHandler`:** `ticket.getDifficultyLevel() <= 5` ve `juniorTech.canHandle(ticket) == true` koşullarını sağlayan en az yüklü `JuniorTech` personelini atar. Yetki aşımı varsa (örn. zorluk `8`, acil tesis talebi veya yüksek maliyetli parça) reddetme gerekçesini iz kaydına ekleyip `nextHandler`'a devreder.
3. **`SeniorTechHandler`:** Zorluk seviyesi `6–10` olan, acil veya yüksek maliyetli talepleri en uygun `SeniorTech` personeline atar. Ayrıca `1.000 TL+` yedek parça kullanımında `JuniorTech` tarafından başlatılan maliyet onay taleplerini sonuçlandırır.

### 2. Observer Pattern (`com.campus.service.core.pattern.observer`)
`TicketSubject` üzerinde gerçekleşen her olay (`TICKET_CREATED`, `CHAIN_STEP`, `CHRONIC_ASSET_ALERT`, `COST_APPROVAL_REQUIRED`, `PART_APPROVED`, `SLA_BREACHED`, `STATUS_IN_PROGRESS`, `STATUS_RESOLVED`, `TICKET_RATED`) kayıtlı tüm `TicketObserver` nesnelerine eşzamanlı yayınlanır:
* **`DatabaseAuditObserver`:** Olayı kaynak bileşen adı ve zaman damgasıyla SQL `ticket_logs` tablosuna yazar.
* **`LiveDashboardObserver`:** Açık tutulan SSE (`GET /api/stream`) kanalları üzerinden hem mobil takip ekranına hem de masaüstü kontrol merkezine canlı JSON verisi iter.

---

## 📐 4. UML Sınıf Diyagramı (Mermaid Class Diagram)

```mermaid
classDiagram
    direction TB

    class SupportTicket {
        <<abstract>>
        -long id
        -String ticketCode
        -String requesterName
        -String locationOrDevice
        -String description
        -int difficultyLevel
        -TicketStatus status
        -Long assignedTechnicianId
        -String assetCode
        -boolean chronicAssetBonus
        -Long usedPartId
        -double partCost
        -boolean requiresApproval
        -ApprovalStatus approvalStatus
        -LocalDateTime slaDeadline
        -boolean slaBreached
        -Integer rating
        -String ratingComment
        +getTicketType()* String
        +calculatePriorityScore()* int
        +getSpecificDetails()* String
        +getDefaultSlaMinutes()* int
    }

    class HardwareIssue {
        -double estimatedPartCost
        -boolean underWarranty
        +getEffectivePartCost() double
        +requiresSeniorCostApproval() boolean
    }

    class SoftwareIssue {
        -String operatingSystem
        -boolean remoteAccessAllowed
    }

    class UrgentFacilityIssue {
        -String buildingBlock
        -int slaMinutes
    }

    SupportTicket <|-- HardwareIssue
    SupportTicket <|-- SoftwareIssue
    SupportTicket <|-- UrgentFacilityIssue

    class Technician {
        <<abstract>>
        -long id
        -String fullName
        -String specialty
        -int maxDifficultyLimit
        -int activeTicketCount
        -double averageRating
        -int ratingCount
        +canHandle(SupportTicket)* boolean
        +getRankTitle()* String
    }

    class JuniorTech {
        +canHandle(SupportTicket) boolean
        +getRankTitle() String
    }

    class SeniorTech {
        +canHandle(SupportTicket) boolean
        +getRankTitle() String
    }

    Technician <|-- JuniorTech
    Technician <|-- SeniorTech

    class CampusAsset {
        <<abstract>>
        -long id
        -String assetCode
        -String name
        -String location
        -LocalDate purchaseDate
        -LocalDate warrantyEndDate
        -int faultCount
        +getAssetCategory()* String
        +isUnderWarranty()* boolean
        +isChronicFaulty()* boolean
        +getTechnicalSpecs()* String
    }

    class ProjectorAsset {
        -int lampHoursUsed
        -int lampLifeLimit
        -String resolution
    }

    class LabComputerAsset {
        -String cpuSpec
        -String ramSpec
        -String operatingSystem
    }

    class NetworkAsset {
        -int portCount
        -String ipAddress
        -String deviceRole
    }

    CampusAsset <|-- ProjectorAsset
    CampusAsset <|-- LabComputerAsset
    CampusAsset <|-- NetworkAsset

    class SparePart {
        -long id
        -String partName
        -int stockQuantity
        -double unitPrice
        +requiresSeniorApproval() boolean
    }

    class ApprovalStatus {
        <<enumeration>>
        NONE
        PENDING_APPROVAL
        APPROVED
    }

    class TicketStatus {
        <<enumeration>>
        OPEN
        ASSIGNED
        IN_PROGRESS
        RESOLVED
    }

    class TicketHandler {
        <<abstract>>
        #TicketHandler nextHandler
        +setNext(TicketHandler) TicketHandler
        +assignTicket(SupportTicket) Technician
        +assignTicketWithTrace(SupportTicket, List) Technician
        #handle(SupportTicket, List)* Technician
    }

    class TriageAndUrgencyHandler {
        #handle(SupportTicket, List) Technician
    }

    class JuniorTechHandler {
        -TechnicianRepository technicianRepository
        #handle(SupportTicket, List) Technician
    }

    class SeniorTechHandler {
        -TechnicianRepository technicianRepository
        #handle(SupportTicket, List) Technician
    }

    TicketHandler <|-- TriageAndUrgencyHandler
    TicketHandler <|-- JuniorTechHandler
    TicketHandler <|-- SeniorTechHandler
    TicketHandler --> TicketHandler : nextHandler

    class TicketSubject {
        -List~TicketObserver~ observers
        +attach(TicketObserver) void
        +detach(TicketObserver) void
        +notifyObservers(SupportTicket, String, String, String) void
    }

    class TicketObserver {
        <<interface>>
        +update(SupportTicket, String, String, String) void
    }

    class DatabaseAuditObserver {
        -TicketLogRepository logRepository
        +update(SupportTicket, String, String, String) void
    }

    class LiveDashboardObserver {
        -List~SseClient~ clients
        +update(SupportTicket, String, String, String) void
    }

    TicketSubject o-- TicketObserver : notifies
    TicketObserver <|.. DatabaseAuditObserver
    TicketObserver <|.. LiveDashboardObserver

    SupportTicket --> Technician : assignedTechnicianId
    SupportTicket --> CampusAsset : assetCode
    SupportTicket --> SparePart : usedPartId
    SupportTicket --> ApprovalStatus : approvalStatus
    SupportTicket --> TicketStatus : status
```

---

## 🗄️ 5. Veritabanı Şeması ve ER Diyagramı

Veri katmanı standart JDBC ile dosya tabanlı **SQLite (`./data/campus_service_db.sqlite`)** üzerinde çalışır (`DB_URL` ortam değişkeniyle tek satırda MySQL/PostgreSQL'e geçirilebilir). Tam DDL ve başlangıç `INSERT` verileri [`docs/schema.sql`](docs/schema.sql) dosyasında yer almaktadır.

```mermaid
erDiagram
    TECHNICIANS ||--o{ TICKETS : "assigned_technician_id"
    ASSETS ||--o{ TICKETS : "asset_code"
    SPARE_PARTS ||--o{ TICKETS : "used_part_id"
    TICKETS ||--o{ TICKET_LOGS : "ticket_id"

    TECHNICIANS {
        INTEGER id PK
        VARCHAR full_name
        VARCHAR rank_type
        VARCHAR specialty
        INTEGER max_difficulty_limit
        INTEGER active_ticket_count
        REAL average_rating
        INTEGER rating_count
    }

    ASSETS {
        INTEGER id PK
        VARCHAR asset_code UK
        VARCHAR asset_category
        VARCHAR name
        VARCHAR location
        VARCHAR purchase_date
        VARCHAR warranty_end_date
        INTEGER fault_count
    }

    SPARE_PARTS {
        INTEGER id PK
        VARCHAR part_name UK
        INTEGER stock_quantity
        REAL unit_price
    }

    TICKETS {
        INTEGER id PK
        VARCHAR ticket_code UK
        VARCHAR ticket_type
        VARCHAR requester_name
        VARCHAR location_or_device
        INTEGER difficulty_level
        VARCHAR status
        INTEGER assigned_technician_id FK
        INTEGER priority_score
        VARCHAR asset_code FK
        INTEGER chronic_asset_bonus
        INTEGER used_part_id FK
        REAL part_cost
        VARCHAR approval_status
        VARCHAR sla_deadline
        INTEGER sla_breached
        INTEGER rating
        TEXT rating_comment
    }

    TICKET_LOGS {
        INTEGER id PK
        INTEGER ticket_id FK
        VARCHAR ticket_code
        VARCHAR source_component
        VARCHAR event_type
        TEXT message
        VARCHAR created_at
    }
```

---

## 📂 6. Proje Dizin Yapısı

```text
proce/
├── docs/
│   ├── schema.sql                  # Tüm SQL tabloları + örnek başlangıç INSERT verileri
│   └── screenshots/                # Mobil ve masaüstü ekran görüntüleri klasörü
├── scripts/
│   └── smoke-test.ps1              # 25 adımlı uçtan uca HTTP/SQL doğrulama betiği
├── src/main/
│   ├── java/com/campus/service/
│   │   ├── Main.java               # Gömülü HttpServer (0.0.0.0:8080), DI ve SLA zamanlayıcısı
│   │   └── core/
│   │       ├── controller/         # ApiController (REST + SSE) & StaticFileController
│   │       ├── model/              # SupportTicket, Technician, SparePart, Status Enum'ları
│   │       │   └── asset/          # CampusAsset -> ProjectorAsset, LabComputerAsset, NetworkAsset
│   │       ├── pattern/
│   │       │   ├── chain/          # TicketHandler -> Triage, JuniorTech, SeniorTech
│   │       │   └── observer/       # TicketSubject, TicketObserver, DatabaseAudit, LiveDashboard
│   │       ├── repository/         # DatabaseManager + 5 JDBC Repository sınıfı
│   │       ├── service/            # TicketService iş kuralları orkestrasyonu
│   │       └── util/               # NetworkUtils (LAN IP), QrCodeGenerator (ZXing), JsonUtil
│   └── resources/
│       ├── schema.sql              # Otomatik şema başlatıcı
│       └── static/                 # Modern SaaS Mobil (mobile.*) & Masaüstü (dashboard.*) UI
├── pom.xml                         # Maven proje yapılandırması (Java 17)
├── run.ps1                         # Tek komutla derleme ve başlatma (PowerShell)
└── run.bat                         # Çift tıklamayla çalıştırma (Windows CMD)
```

---

## 🚀 7. Kurulum, Çalıştırma ve 2 Dakikalık Canlı Demo Senaryosu

### Gereksinimler
* **JDK 17** veya üzeri (Harici Tomcat, MySQL veya Node.js kurulumu **gerekmez**).

### Tek Komutla Başlatma
**Windows (PowerShell veya Çift Tıklama):**
```powershell
.\run.ps1
# veya doğrudan run.bat dosyasına çift tıklayın
```

**Maven Kurulu Sistemlerde (Windows / macOS / Linux):**
```bash
mvn clean compile exec:java
```

Sunucu ayağa kalktığında konsolda telefon bağlantı adresini yazdırır:
```text
Sunucu Dinleme Adresi    : 0.0.0.0:8080
Telefon Bağlantı Adresi  : http://192.168.x.x:8080
Örnek Cihaz QR Sayfası   : http://192.168.x.x:8080/device/PRJ-B204
Teknik Ekip Panosu (PC)  : http://localhost:8080/dashboard
```

### 🎯 Sunum İçin 2 Dakikalık Canlı Demo Adımları
1. **QR ile Bağlantı:** Bilgisayarda `http://localhost:8080/dashboard` ekranını açın; üst bardaki **QR Kod** butonuna tıklayıp aynı Wi-Fi ağındaki telefonunuzla okutun.
2. **Kronik Cihaz Künyesi & `+20` Öncelik:** Telefondan **`PRJ-B204`** cihaz kartına dokunun; kırmızı **"KRONİK ARIZA UYARISI"** bandının açıldığını gösterin. Hızlı etiketlerden *"Görüntü Gelmiyor"* seçip zorluk `4` ile talebi gönderin.
3. **Sorumluluk Zinciri & Canlı Konsol:** Bilgisayar ekranında sağ alttaki **"Canlı OOP & Pattern Akışı"** çekmecesini açarak talebin `Triage -> JuniorTechHandler -> DatabaseAuditObserver` adımlarından geçip anında listeye düştüğünü gösterin.
4. **1.000 TL+ Yedek Parça Maliyet Onayı:** Kart üzerindeki parça menüsünden **`Projeksiyon Lambası (2.400 TL)`** seçip **Parça Kullan**'a tıklayın. Kartın sarı şeritli **`Maliyet Onayı Bekliyor`** durumuna geçtiğini ve stok düşmediğini; ardından **Maliyeti Onayla** butonuna basınca (`SeniorTech` onayı) stoğun `3 -> 2` düştüğünü gösterin.
5. **Canlı SLA İhlal Testi:** Karttaki **SLA Süresini Test Et** butonuna basarak sayacın kırmızı **`SLA SÜRESİ AŞILDI`** durumuna geçtiğini ve telefona anlık uyarı düştüğünü gösterin.
6. **Çözüm & Yıldız Puanlama:** Bilgisayardan **Tamamlandı Yap** butonuna basın. Telefon ekranını hiç yenilemeden stepper'ın 4. adıma geçtiğini ve **Hizmeti Değerlendir** kartının açıldığını gösterin; telefondan `5 ★` verip gönderdiğiniz saniye bilgisayardaki **Teknisyen Performans Karnesi** ve **KPI Ortalama Puan** kartının canlı güncellendiğini doğrulayın.

---

## 🖼️ 8. Ekran Görüntüleri

> Ekran görüntüleri [`docs/screenshots/`](docs/screenshots/) dizininde tutulmaktadır.

### 1. Mobil Ekran — QR Demirbaş Kimlik Kartı & Kronik Arıza Uyarısı (`/`)
![Mobil Cihaz Künyesi ve Arıza Bildirim Formu](docs/screenshots/mobile-device-card.png)

### 2. Mobil Ekran — 4 Aşamalı Canlı Stepper & Yıldız Değerlendirme (`/?code=ARZ-XXXX`)
![Mobil Canlı Takip Stepper ve Hizmet Değerlendirme](docs/screenshots/mobile-live-stepper.png)

### 3. Bilgisayar Ekranı — Teknik Ekip Kontrol Merkezi & Canlı OOP Konsolu (`/dashboard`)
![Teknik Ekip Kontrol Merkezi](docs/screenshots/desktop-dashboard.png)
