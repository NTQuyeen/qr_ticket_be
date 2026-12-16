package com.example.qrticket.dto.booking;

import com.example.qrticket.entity.Ticket;

import java.time.LocalDateTime;

public class TicketResponse {

    private Long id;
    private String ticketCode;
    private String qrToken;
    private String status;
    private LocalDateTime createdAt;

    public TicketResponse() {
    }

    public static TicketResponse fromEntity(Ticket ticket) {

        TicketResponse response = new TicketResponse();

        response.id = ticket.getId();
        response.ticketCode = ticket.getTicketCode();
        response.qrToken = ticket.getQrToken();
        response.status = ticket.getStatus().name();
        response.createdAt = ticket.getCreatedAt();

        return response;
    }

    public Long getId() {
        return id;
    }

    public String getTicketCode() {
        return ticketCode;
    }

    public String getQrToken() {
        return qrToken;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}