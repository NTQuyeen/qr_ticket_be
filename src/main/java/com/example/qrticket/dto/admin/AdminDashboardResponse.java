package com.example.qrticket.dto.admin;

import java.math.BigDecimal;

public class AdminDashboardResponse {

    private final long totalParticipants;
    private final long activeParticipants;

    private final long totalOrganizers;
    private final long activeOrganizers;

    private final long totalCategories;

    private final long totalEvents;
    private final long publishedEvents;
    private final long cancelledEvents;

    private final long confirmedBookings;
    private final long soldTickets;
    private final long checkedInTickets;

    private final BigDecimal confirmedBookingValue;

    public AdminDashboardResponse(
            long totalParticipants,
            long activeParticipants,
            long totalOrganizers,
            long activeOrganizers,
            long totalCategories,
            long totalEvents,
            long publishedEvents,
            long cancelledEvents,
            long confirmedBookings,
            long soldTickets,
            long checkedInTickets,
            BigDecimal confirmedBookingValue
    ) {
        this.totalParticipants = totalParticipants;
        this.activeParticipants = activeParticipants;
        this.totalOrganizers = totalOrganizers;
        this.activeOrganizers = activeOrganizers;
        this.totalCategories = totalCategories;
        this.totalEvents = totalEvents;
        this.publishedEvents = publishedEvents;
        this.cancelledEvents = cancelledEvents;
        this.confirmedBookings = confirmedBookings;
        this.soldTickets = soldTickets;
        this.checkedInTickets = checkedInTickets;
        this.confirmedBookingValue = confirmedBookingValue;
    }

    public long getTotalParticipants() {
        return totalParticipants;
    }

    public long getActiveParticipants() {
        return activeParticipants;
    }

    public long getTotalOrganizers() {
        return totalOrganizers;
    }

    public long getActiveOrganizers() {
        return activeOrganizers;
    }

    public long getTotalCategories() {
        return totalCategories;
    }

    public long getTotalEvents() {
        return totalEvents;
    }

    public long getPublishedEvents() {
        return publishedEvents;
    }

    public long getCancelledEvents() {
        return cancelledEvents;
    }

    public long getConfirmedBookings() {
        return confirmedBookings;
    }

    public long getSoldTickets() {
        return soldTickets;
    }

    public long getCheckedInTickets() {
        return checkedInTickets;
    }

    public BigDecimal getConfirmedBookingValue() {
        return confirmedBookingValue;
    }
}