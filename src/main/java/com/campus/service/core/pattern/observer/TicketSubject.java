package com.campus.service.core.pattern.observer;

import com.campus.service.core.model.SupportTicket;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Observer (Gözlemci) tasarım deseni Subject (Yayıncı) sınıfı.
 *
 * <p><b>OOP &amp; Tasarım Deseni:</b> Durum değişikliklerinde, SLA ihlallerinde ve yıldız puanlamalarında
 * somut gözlemci sınıflarına ({@link DatabaseAuditObserver}, {@link LiveDashboardObserver}) doğrudan bağımlı
 * olmadan {@link TicketObserver} arayüzü üzerinden çok biçimli (polymorphic) bildirim yayınlar.</p>
 */
public class TicketSubject {
    private static final Logger LOG = LoggerFactory.getLogger(TicketSubject.class);
    private final List<TicketObserver> observers = new CopyOnWriteArrayList<>();

    public void attach(TicketObserver observer) {
        if (observer != null && !observers.contains(observer)) {
            observers.add(observer);
        }
    }

    public void detach(TicketObserver observer) {
        observers.remove(observer);
    }

    public void notifyObservers(SupportTicket ticket, String message) {
        notifyObservers(ticket, "STATUS_CHANGE", "TicketSubject", message);
    }

    public void notifyObservers(SupportTicket ticket, String eventType, String sourceComponent, String message) {
        for (TicketObserver observer : observers) {
            try {
                observer.update(ticket, eventType, sourceComponent, message);
            } catch (Exception e) {
                LOG.warn("Observer bildirimi hatasi ({}): {}", observer.getClass().getSimpleName(), e.getMessage());
            }
        }
    }
}
