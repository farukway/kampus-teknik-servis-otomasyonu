package com.campus.service.core.model;

import java.time.LocalDateTime;

/**
 * ticket_logs SQL tablosundaki denetim ve OOP desen iz kaydi modeli.
 */
public class TicketLog {
    private long id;
    private Long ticketId;
    private String ticketCode;
    private String sourceComponent;
    private String eventType;
    private String message;
    private LocalDateTime createdAt;

    public TicketLog(long id, Long ticketId, String ticketCode, String sourceComponent,
                     String eventType, String message, LocalDateTime createdAt) {
        this.id = id;
        this.ticketId = ticketId;
        this.ticketCode = ticketCode;
        this.sourceComponent = sourceComponent;
        this.eventType = eventType;
        this.message = message;
        this.createdAt = createdAt;
    }

    public long getId() { return id; }
    public Long getTicketId() { return ticketId; }
    public String getTicketCode() { return ticketCode; }
    public String getSourceComponent() { return sourceComponent; }
    public String getEventType() { return eventType; }
    public String getMessage() { return message; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
