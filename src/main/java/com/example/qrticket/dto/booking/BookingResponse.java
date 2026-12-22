package com.example.qrticket.dto.booking;

import com.example.qrticket.dto.payment.PaymentResponse;
import com.example.qrticket.entity.Booking;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class BookingResponse {

    private Long id;
    private String bookingCode;
    private Long userId;
    private BigDecimal totalAmount;
    private String status;
    private LocalDateTime bookedAt;
    private LocalDateTime updatedAt;
    private LocalDateTime expiresAt;
    private PaymentResponse latestPayment;
    private List<BookingItemResponse> items;

    public BookingResponse() {
    }

    public BookingResponse(
            Booking booking,
            List<BookingItemResponse> items) {
        this(booking, items, null);
    }

    public BookingResponse(
            Booking booking,
            List<BookingItemResponse> items,
            PaymentResponse latestPayment) {
        this.id = booking.getId();
        this.bookingCode = booking.getBookingCode();
        this.userId = booking.getUser().getId();
        this.totalAmount = booking.getTotalAmount();
        this.status = booking.getStatus().name();
        this.bookedAt = booking.getBookedAt();
        this.updatedAt = booking.getUpdatedAt();
        this.expiresAt = booking.getExpiresAt();
        this.latestPayment = latestPayment;
        this.items = items;
    }

    public Long getId() {
        return id;
    }

    public String getBookingCode() {
        return bookingCode;
    }

    public Long getUserId() {
        return userId;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getBookedAt() {
        return bookedAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public PaymentResponse getLatestPayment() {
        return latestPayment;
    }

    public List<BookingItemResponse> getItems() {
        return items;
    }
}
