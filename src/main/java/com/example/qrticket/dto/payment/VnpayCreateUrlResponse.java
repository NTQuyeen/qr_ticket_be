package com.example.qrticket.dto.payment;

import java.time.LocalDateTime;

public class VnpayCreateUrlResponse {

    private Long paymentId;
    private Long bookingId;
    private String transactionCode;
    private String paymentUrl;
    private String returnUrl;
    private LocalDateTime expiresAt;

    public VnpayCreateUrlResponse() {
    }

    public VnpayCreateUrlResponse(
            Long paymentId,
            Long bookingId,
            String transactionCode,
            String paymentUrl,
            String returnUrl,
            LocalDateTime expiresAt) {
        this.paymentId = paymentId;
        this.bookingId = bookingId;
        this.transactionCode = transactionCode;
        this.paymentUrl = paymentUrl;
        this.returnUrl = returnUrl;
        this.expiresAt = expiresAt;
    }

    public Long getPaymentId() {
        return paymentId;
    }

    public Long getBookingId() {
        return bookingId;
    }

    public String getTransactionCode() {
        return transactionCode;
    }

    public String getPaymentUrl() {
        return paymentUrl;
    }

    public String getReturnUrl() {
        return returnUrl;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }
}
