package com.example.qrticket.dto.booking;

import com.example.qrticket.entity.BookingItem;
import com.example.qrticket.entity.Ticket;

import java.math.BigDecimal;
import java.util.List;

public class BookingItemResponse {

    private Long id;

    private Long ticketTypeId;
    private String ticketTypeName;

    private Integer quantity;

    private BigDecimal unitPrice;
    private BigDecimal subtotal;

    private List<TicketResponse> tickets;

    public BookingItemResponse() {
    }

    public static BookingItemResponse fromEntity(
            BookingItem item,
            List<Ticket> tickets
    ) {

        BookingItemResponse response =
                new BookingItemResponse();

        response.id = item.getId();

        response.ticketTypeId =
                item.getTicketType().getId();

        response.ticketTypeName =
                item.getTicketType().getName();

        response.quantity = item.getQuantity();

        response.unitPrice = item.getUnitPrice();

        response.subtotal = item.getSubtotal();

        response.tickets = tickets.stream()
                .map(TicketResponse::fromEntity)
                .toList();

        return response;
    }

    public Long getId() {
        return id;
    }

    public Long getTicketTypeId() {
        return ticketTypeId;
    }

    public String getTicketTypeName() {
        return ticketTypeName;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public List<TicketResponse> getTickets() {
        return tickets;
    }
}