package com.example.qrticket.dto.tickettype;

import com.example.qrticket.entity.TicketType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class TicketTypeResponse {

    private Long id;
    private Long eventId;

    private String name;
    private String description;

    private BigDecimal price;

    private Integer quantity;
    private Integer soldQuantity;
    private Integer availableQuantity;

    private LocalDateTime saleStart;
    private LocalDateTime saleEnd;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public TicketTypeResponse() {
    }

    public static TicketTypeResponse fromEntity(TicketType ticketType) {

        TicketTypeResponse response = new TicketTypeResponse();

        response.id = ticketType.getId();
        response.eventId = ticketType.getEvent().getId();

        response.name = ticketType.getName();
        response.description = ticketType.getDescription();

        response.price = ticketType.getPrice();

        response.quantity = ticketType.getQuantity();
        response.soldQuantity = ticketType.getSoldQuantity();

        response.availableQuantity =
                ticketType.getQuantity()
                        - ticketType.getSoldQuantity();

        response.saleStart = ticketType.getSaleStart();
        response.saleEnd = ticketType.getSaleEnd();

        response.createdAt = ticketType.getCreatedAt();
        response.updatedAt = ticketType.getUpdatedAt();

        return response;
    }

    public Long getId() {
        return id;
    }

    public Long getEventId() {
        return eventId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public Integer getSoldQuantity() {
        return soldQuantity;
    }

    public Integer getAvailableQuantity() {
        return availableQuantity;
    }

    public LocalDateTime getSaleStart() {
        return saleStart;
    }

    public LocalDateTime getSaleEnd() {
        return saleEnd;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}