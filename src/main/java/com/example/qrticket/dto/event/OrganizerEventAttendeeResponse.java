
package com.example.qrticket.dto.event;

public class OrganizerEventAttendeeResponse {

    private Long bookingId;
    private String bookingCode;
    private String name;
    private String email;
    private String ticketTypeName;
    private long quantity;
    private long checkedInTickets;
    private long notCheckedInTickets;
    private long cancelledTickets;

    public OrganizerEventAttendeeResponse() {
    }

    public OrganizerEventAttendeeResponse(
            Long bookingId,
            String bookingCode,
            String name,
            String email,
            String ticketTypeName,
            long quantity,
            long checkedInTickets,
            long notCheckedInTickets,
            long cancelledTickets
    ) {
        this.bookingId = bookingId;
        this.bookingCode = bookingCode;
        this.name = name;
        this.email = email;
        this.ticketTypeName = ticketTypeName;
        this.quantity = quantity;
        this.checkedInTickets = checkedInTickets;
        this.notCheckedInTickets = notCheckedInTickets;
        this.cancelledTickets = cancelledTickets;
    }

    public Long getBookingId() {
        return bookingId;
    }

    public String getBookingCode() {
        return bookingCode;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getTicketTypeName() {
        return ticketTypeName;
    }

    public long getQuantity() {
        return quantity;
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
