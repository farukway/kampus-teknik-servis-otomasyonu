package com.campus.service.core.pattern.observer;

import com.campus.service.core.model.SupportTicket;

/**
 * <b>Observer (Gözlemci)</b> tasarım deseni sözleşme arayüzü (Abstraction &amp; Polymorphism).
 *
 * <p>{@link TicketSubject} üzerinde gerçekleşen durum geçişlerini, zincir kararlarını, SLA süre aşımlarını
 * ve öğrenci yıldız değerlendirmelerini dinleyen tüm bileşenler bu arayüzü uygular.</p>
 */
public interface TicketObserver {
    void update(SupportTicket ticket, String eventType, String sourceComponent, String message);
}
