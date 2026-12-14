package com.campus.service.core.pattern.observer;

import com.campus.service.core.model.SupportTicket;
import com.campus.service.core.repository.TicketLogRepository;

/**
 * Somut Gözlemci 1: Veritabanı Denetim Gözlemcisi (Observer Pattern).
 *
 * <p>Tetiklenen her talep olayını, sorumluluk zinciri kararını ve durum değişikliğini zaman damgasıyla
 * birlikte SQL {@code ticket_logs} tablosuna kalıcı olarak kaydeder.</p>
 */
public class DatabaseAuditObserver implements TicketObserver {
    private final TicketLogRepository logRepository;

    public DatabaseAuditObserver(TicketLogRepository logRepository) {
        this.logRepository = logRepository;
    }

    @Override
    public void update(SupportTicket ticket, String eventType, String sourceComponent, String message) {
        Long ticketId = (ticket != null && ticket.getId() > 0) ? ticket.getId() : null;
        String ticketCode = ticket != null ? ticket.getTicketCode() : "SYSTEM";
        String component = (sourceComponent != null && !sourceComponent.isBlank())
                ? sourceComponent
                : "DatabaseAuditObserver";
        logRepository.insert(ticketId, ticketCode, component, eventType, message);
    }
}
