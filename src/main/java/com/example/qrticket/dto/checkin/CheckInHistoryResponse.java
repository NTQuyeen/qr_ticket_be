
package com.example.qrticket.dto.checkin;

import com.example.qrticket.entity.CheckIn;

import java.time.LocalDateTime;

public class CheckInHistoryResponse {

    private Long checkInId;
    private Long eventId;
    private String eventTitle;
    private Long ticketId;
    private String ticketCode;
    private String ticketStatus;
    private String bookingCode;
    private String participantName;
    private String participantEmail;
    private String ticketTypeName;
    private LocalDateTime checkedInAt;
    private String checkedInByName;

    public CheckInHistoryResponse(CheckIn checkIn) {
        var ticket = checkIn.getTicket();
        var bookingItem = ticket.getBookingItem();
        var booking = bookingItem.getBooking();
        var user = booking.getUser();
        var ticketType = bookingItem.getTicketType();
        var event = ticketType.getEvent();

        this.checkInId = checkIn.getId();
        this.eventId = event.getId();
        this.eventTitle = event.getTitle();
        this.ticketId = ticket.getId();
        this.ticketCode = ticket.getTicketCode();
        this.ticketStatus = ticket.getStatus().name();
        this.bookingCode = booking.getBookingCode();
        this.participantName = user.getName();
        this.participantEmail = user.getEmail();
        this.ticketTypeName = ticketType.getName();
        this.checkedInAt = checkIn.getCheckedInAt();
        this.checkedInByName = checkIn.getCheckedInBy().getName();
    }

    public Long getCheckInId() { return checkInId; }
    public Long getEventId() { return eventId; }
    public String getEventTitle() { return eventTitle; }
    public Long getTicketId() { return ticketId; }
    public String getTicketCode() { return ticketCode; }
    public String getTicketStatus() { return ticketStatus; }
    public String getBookingCode() { return bookingCode; }
    public String getParticipantName() { return participantName; }
    public String getParticipantEmail() { return participantEmail; }
    public String getTicketTypeName() { return ticketTypeName; }
    public LocalDateTime getCheckedInAt() { return checkedInAt; }
    public String getCheckedInByName() { return checkedInByName; }
}
