package com.example.qrticket.dto.checkin;

import com.example.qrticket.entity.CheckIn;
import com.example.qrticket.entity.Ticket;

import java.time.LocalDateTime;

public class CheckInResponse {

    private Long checkInId;
    private Long ticketId;
    private String ticketCode;
    private String ticketStatus;
    private String message;
    private LocalDateTime checkedInAt;
    private Long checkedInBy;

    public CheckInResponse() {
    }

    public static CheckInResponse fromEntity(
            CheckIn checkIn,
            Ticket ticket,
            String message
    ) {
        CheckInResponse response = new CheckInResponse();

        response.checkInId = checkIn.getId();
        response.ticketId = ticket.getId();
        response.ticketCode = ticket.getTicketCode();
        response.ticketStatus = ticket.getStatus().name();
        response.message = message;
        response.checkedInAt = checkIn.getCheckedInAt();
        response.checkedInBy = checkIn.getCheckedInBy().getId();

        return response;
    }

    public Long getCheckInId() {
        return checkInId;
    }

    public Long getTicketId() {
        return ticketId;
    }

    public String getTicketCode() {
        return ticketCode;
    }

    public String getTicketStatus() {
        return ticketStatus;
    }

    public String getMessage() {
        return message;
    }

    public LocalDateTime getCheckedInAt() {
        return checkedInAt;
    }

    public Long getCheckedInBy() {
        return checkedInBy;
    }
}