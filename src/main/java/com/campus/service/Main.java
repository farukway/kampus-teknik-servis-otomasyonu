package com.campus.service;

import com.campus.service.core.controller.ApiController;
import com.campus.service.core.controller.StaticFileController;
import com.campus.service.core.pattern.chain.JuniorTechHandler;
import com.campus.service.core.pattern.chain.SeniorTechHandler;
import com.campus.service.core.pattern.chain.TicketHandler;
import com.campus.service.core.pattern.chain.TriageAndUrgencyHandler;
import com.campus.service.core.pattern.observer.DatabaseAuditObserver;
import com.campus.service.core.pattern.observer.LiveDashboardObserver;
import com.campus.service.core.pattern.observer.TicketSubject;
import com.campus.service.core.repository.AssetRepository;
import com.campus.service.core.repository.DatabaseManager;
import com.campus.service.core.repository.SparePartRepository;
import com.campus.service.core.repository.TechnicianRepository;
import com.campus.service.core.repository.TicketLogRepository;
import com.campus.service.core.repository.TicketRepository;
import com.campus.service.core.service.TicketService;
import com.campus.service.core.util.NetworkUtils;
import com.sun.net.httpserver.HttpServer;

import java.net.BindException;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Teknik Servis & Kampus Ariza Takip Otomasyonu ana giris noktasi.
 * Gomulu HttpServer'i 0.0.0.0:8080 uzerinde baslatir, SQLite veritabanini hazirlar,
 * Chain of Responsibility, Observer, Demirbas/Kronik Ariza, Yedek Parca ve Canli SLA modullerini baglar.
 */
public class Main {
    public static void main(String[] args) throws Exception {
        int requestedPort = 8080;
        boolean portExplicit = false;
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.isBlank()) {
            requestedPort = Integer.parseInt(envPort.trim());
            portExplicit = true;
        }

        // 1. Kalici SQL veritabani, sema kurulumu ve guvenli migrasyon
        DatabaseManager dbManager = new DatabaseManager();
        dbManager.initializeSchema();

        TechnicianRepository technicianRepository = new TechnicianRepository(dbManager);
        TicketRepository ticketRepository = new TicketRepository(dbManager);
        TicketLogRepository logRepository = new TicketLogRepository(dbManager);
        AssetRepository assetRepository = new AssetRepository(dbManager);
        SparePartRepository sparePartRepository = new SparePartRepository(dbManager);

        // 2. Chain of Responsibility zinciri: Triage -> JuniorTech -> SeniorTech
        TicketHandler triageHandler = new TriageAndUrgencyHandler();
        TicketHandler juniorHandler = new JuniorTechHandler(technicianRepository);
        TicketHandler seniorHandler = new SeniorTechHandler(technicianRepository);
        triageHandler.setNext(juniorHandler).setNext(seniorHandler);

        // 3. Observer Pattern: TicketSubject -> DatabaseAuditObserver + LiveDashboardObserver
        TicketSubject ticketSubject = new TicketSubject();
        DatabaseAuditObserver auditObserver = new DatabaseAuditObserver(logRepository);
        LiveDashboardObserver liveObserver = new LiveDashboardObserver(technicianRepository);
        ticketSubject.attach(auditObserver);
        ticketSubject.attach(liveObserver);

        // 4. Servis katmani ve ornek baslangic verileri
        TicketService ticketService = new TicketService(
                ticketRepository, technicianRepository, logRepository,
                assetRepository, sparePartRepository, triageHandler, ticketSubject
        );
        ticketService.seedInitialDataIfEmpty();

        // 5. Gercek yerel LAN IP tespiti
        String lanIp = NetworkUtils.detectLocalLanIp();

        // 6. Gomulu HTTP sunucusu (0.0.0.0:8080; port doluysa otomatik sonraki bos porta gecer)
        HttpServer server = null;
        int port = requestedPort;
        for (int attempt = 0; attempt < (portExplicit ? 1 : 10); attempt++) {
            try {
                server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
                break;
            } catch (BindException be) {
                if (portExplicit || attempt == 9) {
                    throw be;
                }
                System.out.println("[UYARI] Port " + port + " başka bir uygulama tarafından kullanılıyor, " + (port + 1) + " deneniyor...");
                port++;
            }
        }

        String mobileUrl = "http://" + lanIp + ":" + port;
        String dashboardUrl = "http://" + lanIp + ":" + port + "/dashboard";

        server.createContext("/api", new ApiController(ticketService, liveObserver, lanIp, port, dbManager.getJdbcUrl()));
        server.createContext("/", new StaticFileController());
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();

        // SSE heartbeat & Canli SLA ihlal izleme zamanlayicisi
        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2, r -> {
            Thread t = new Thread(r, "campus-scheduler");
            t.setDaemon(true);
            return t;
        });
        scheduler.scheduleAtFixedRate(liveObserver::sendHeartbeat, 15, 15, TimeUnit.SECONDS);
        scheduler.scheduleAtFixedRate(ticketService::checkSlaBreaches, 10, 10, TimeUnit.SECONDS);

        System.out.println("=========================================================================");
        System.out.println("  KAMPÜS TEKNİK SERVİS & ARIZA TAKİP OTOMASYONU BAŞLATILDI");
        System.out.println("=========================================================================");
        System.out.println("  Sunucu Dinleme Adresi    : 0.0.0.0:" + port);
        System.out.println("  Telefon Bağlantı Adresi  : " + mobileUrl);
        System.out.println("  Örnek Cihaz QR Sayfası   : " + mobileUrl + "/device/PRJ-B204");
        System.out.println("  Teknik Ekip Panosu (LAN) : " + dashboardUrl);
        System.out.println("  Teknik Ekip Panosu (PC)  : http://localhost:" + port + "/dashboard");
        System.out.println("  Veritabanı (SQLite)      : " + dbManager.getJdbcUrl());
        System.out.println("=========================================================================");
    }
}
