package com.campus.service.core.pattern.chain;

import com.campus.service.core.model.SupportTicket;
import com.campus.service.core.model.Technician;

import java.util.ArrayList;
import java.util.List;

/**
 * <b>Chain of Responsibility (Sorumluluk Zinciri)</b> tasarım deseninin soyut işleyici sınıfı.
 *
 * <p>İstemciyi (servis katmanını) hangi teknisyen sınıfının atama yapacağı detayından soyutlar;
 * her halka ({@link TriageAndUrgencyHandler} &rarr; {@link JuniorTechHandler} &rarr; {@link SeniorTechHandler})
 * kendi iş kuralını çalıştırır veya talebi {@link #nextHandler} üzerinden bir sonraki halkaya devreder.</p>
 */
public abstract class TicketHandler {
    protected TicketHandler nextHandler;
    protected final List<String> lastTraceSteps = new ArrayList<>();

    public TicketHandler setNext(TicketHandler nextHandler) {
        this.nextHandler = nextHandler;
        return nextHandler;
    }

    public Technician assignTicket(SupportTicket ticket) {
        List<String> trace = new ArrayList<>();
        Technician assigned = handle(ticket, trace);
        synchronized (lastTraceSteps) {
            lastTraceSteps.clear();
            lastTraceSteps.addAll(trace);
        }
        return assigned;
    }

    public Technician assignTicketWithTrace(SupportTicket ticket, List<String> traceSteps) {
        return handle(ticket, traceSteps);
    }

    public List<String> getLastTraceSteps() {
        synchronized (lastTraceSteps) {
            return new ArrayList<>(lastTraceSteps);
        }
    }

    protected abstract Technician handle(SupportTicket ticket, List<String> traceSteps);
}
