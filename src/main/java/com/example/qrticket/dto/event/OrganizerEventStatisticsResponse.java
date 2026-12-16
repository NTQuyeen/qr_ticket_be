
package com.example.qrticket.dto.event;

public class OrganizerEventStatisticsResponse {

    private Long eventId;
    private String eventTitle;
    private long totalTickets;
    private long soldTickets;
    private long remainingTickets;
    private long checkedInTickets;
    private long notCheckedInTickets;
    private long cancelledTickets;

    public OrganizerEventStatisticsResponse() {
    }

    public OrganizerEventStatisticsResponse(
            Long eventId,
            String eventTitle,
            long totalTickets,
            long soldTickets,
            long remainingTickets,
            long checkedInTickets,
            long notCheckedInTickets,
            long cancelledTickets
    ) {
        this.eventId = eventId;
        this.eventTitle = eventTitle;
        this.totalTickets = totalTickets;
        this.soldTickets = soldTickets;
        this.remainingTickets = remainingTickets;
        this.checkedInTickets = checkedInTickets;
        this.notCheckedInTickets = notCheckedInTickets;
        this.cancelledTickets = cancelledTickets;
    }

    public Long getEventId() {
        return eventId;
    }

    public String getEventTitle() {
        return eventTitle;
    }

    public long getTotalTickets() {
        return totalTickets;
    }

    public long getSoldTickets() {
        return soldTickets;
    }

    public long getRemainingTickets() {
        return remainingTickets;
    }

    public long getCheckedInTickets() {
        return checkedInTickets;
    }

    public long getNotCheckedInTickets() {
        return notCheckedInTickets;
    }

    public long getCancelledTickets() {
        return cancelledTickets;
    }
}
