package com.campus.service.core.model;

/**
 * Teknik servis personelinin soyut üst sınıfı (Abstraction, Encapsulation &amp; Polymorphism).
 *
 * <p>Ortak personel kimliği, uzmanlık, maksimum zorluk limiti, aktif iş yükü ve öğrenci memnuniyet
 * ortalaması ({@code averageRating}) alanlarını kapsüller; yetki kontrolünü ({@link #canHandle(SupportTicket)})
 * ve unvan bilgisini ({@link #getRankTitle()}) alt sınıflara devreder.</p>
 */
public abstract class Technician {
    private long id;
    private String fullName;
    private String specialty;
    private int maxDifficultyLimit;
    private int activeTicketCount;
    private double averageRating;
    private int ratingCount;

    protected Technician(long id, String fullName, String specialty, int maxDifficultyLimit,
                         int activeTicketCount, double averageRating, int ratingCount) {
        this.id = id;
        this.fullName = fullName;
        this.specialty = specialty;
        this.maxDifficultyLimit = maxDifficultyLimit;
        this.activeTicketCount = activeTicketCount;
        this.averageRating = averageRating;
        this.ratingCount = ratingCount;
    }

    public abstract boolean canHandle(SupportTicket ticket);
    public abstract String getRankTitle();

    public String getSimpleClassName() {
        return getClass().getSimpleName();
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getSpecialty() { return specialty; }
    public void setSpecialty(String specialty) { this.specialty = specialty; }

    public int getMaxDifficultyLimit() { return maxDifficultyLimit; }
    public void setMaxDifficultyLimit(int maxDifficultyLimit) { this.maxDifficultyLimit = maxDifficultyLimit; }

    public int getActiveTicketCount() { return activeTicketCount; }
    public void setActiveTicketCount(int activeTicketCount) { this.activeTicketCount = activeTicketCount; }

    public double getAverageRating() { return averageRating; }
    public void setAverageRating(double averageRating) { this.averageRating = averageRating; }

    public int getRatingCount() { return ratingCount; }
    public void setRatingCount(int ratingCount) { this.ratingCount = ratingCount; }
}
