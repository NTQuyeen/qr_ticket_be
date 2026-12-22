package com.example.qrticket.dto.payment;

import com.example.qrticket.entity.Payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PaymentResponse {

    private Long id;
    private Long bookingId;
    private BigDecimal amount;
    private String method;
    private String status;
    private String transactionCode;
    private String gatewayTransactionNo;
    private String gatewayResponseCode;
    private String failureReason;
    private LocalDateTime paidAt;
    private LocalDateTime createdAt;

    public PaymentResponse() {
    }

    public static PaymentResponse fromEntity(Payment payment) {
        PaymentResponse response = new PaymentResponse();
        response.id = payment.getId();
        response.bookingId = payment.getBooking() != null ? payment.getBooking().getId() : null;
        response.amount = payment.getAmount();
        response.method = payment.getPaymentMethod() != null ? payment.getPaymentMethod().name() : null;
        response.status = payment.getStatus() != null ? payment.getStatus().name() : null;
        response.transactionCode = payment.getTransactionCode();
        response.gatewayTransactionNo = payment.getGatewayTransactionNo();
        response.gatewayResponseCode = payment.getGatewayResponseCode();
        response.failureReason = payment.getFailureReason();
        response.paidAt = payment.getPaidAt();
        response.createdAt = payment.getCreatedAt();
        return response;
    }

    public Long getId() {
        return id;
    }

    public Long getBookingId() {
        return bookingId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getMethod() {
        return method;
    }

    public String getStatus() {
        return status;
    }

    public String getTransactionCode() {
        return transactionCode;
    }

    public String getGatewayTransactionNo() {
        return gatewayTransactionNo;
    }

    public String getGatewayResponseCode() {
        return gatewayResponseCode;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
