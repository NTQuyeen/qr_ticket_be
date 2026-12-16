package com.example.qrticket.dto.booking;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public class BookingRequest {

    @NotEmpty(message = "Booking items cannot be empty")
    @Valid
    private List<BookingItemRequest> items;

    public BookingRequest() {
    }

    public List<BookingItemRequest> getItems() {
        return items;
    }

    public void setItems(List<BookingItemRequest> items) {
        this.items = items;
    }
}