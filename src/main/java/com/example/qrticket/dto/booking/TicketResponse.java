package com.example.qrticket.dto.booking;

import com.example.qrticket.entity.Booking;
import com.example.qrticket.entity.BookingItem;
import com.example.qrticket.entity.Event;
import com.example.qrticket.entity.Ticket;
import com.example.qrticket.entity.TicketType;

import java.time.LocalDateTime;

public class TicketResponse {

    private Long id;
    private String ticketCode;
    private String qrToken;
    private String status;
    private LocalDateTime createdAt;

    private Long bookingId;
    private String bookingCode;
    private String ticketTypeName;
    private Long eventId;
    private String eventTitle;
    private String eventLocation;
    private LocalDateTime eventStartTime;
    private LocalDateTime eventEndTime;
    private String eventImageUrl;

    public TicketResponse() {
    }

    public static TicketResponse fromEntity(Ticket ticket) {
        TicketResponse response = new TicketResponse();

        response.id = ticket.getId();
        response.ticketCode = ticket.getTicketCode();
        response.qrToken = ticket.getQrToken();
        response.status = ticket.getStatus().name();
        response.createdAt = ticket.getCreatedAt();

        BookingItem bookingItem = ticket.getBookingItem();
        if (bookingItem != null) {
            Booking booking = bookingItem.getBooking();
            if (booking != null) {
                response.bookingId = booking.getId();
                response.bookingCode = booking.getBookingCode();
            }

            TicketType ticketType = bookingItem.getTicketType();
            if (ticketType != null) {
                response.ticketTypeName = ticketType.getName();

                Event event = ticketType.getEvent();
                if (event != null) {
                    response.eventId = event.getId();
                    response.eventTitle = event.getTitle();
                    response.eventLocation = event.getLocation();
                    response.eventStartTime = event.getStartTime();
                    response.eventEndTime = event.getEndTime();
                    response.eventImageUrl = event.getImageUrl();
                }
            }
        }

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

    public Long getBookingId() {
        return bookingId;
    }

    public String getBookingCode() {
        return bookingCode;
    }

    public String getTicketTypeName() {
        return ticketTypeName;
    }

    public Long getEventId() {
        return eventId;
    }

    public String getEventTitle() {
        return eventTitle;
    }

    public String getEventLocation() {
        return eventLocation;
    }

    public LocalDateTime getEventStartTime() {
        return eventStartTime;
    }

    public LocalDateTime getEventEndTime() {
        return eventEndTime;
    }

    public String getEventImageUrl() {
        return eventImageUrl;
    }
}
