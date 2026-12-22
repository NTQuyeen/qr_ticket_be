package com.example.qrticket.dto.payment;

import com.example.qrticket.dto.booking.BookingResponse;

public class VnpayVerifyResponse {

    private boolean success;
    private String responseCode;
    private String message;
    private BookingResponse booking;

    public VnpayVerifyResponse() {
    }

    public VnpayVerifyResponse(
            boolean success,
            String responseCode,
            String message,
            BookingResponse booking) {
        this.success = success;
        this.responseCode = responseCode;
        this.message = message;
        this.booking = booking;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getResponseCode() {
        return responseCode;
    }

    public String getMessage() {
        return message;
    }

    public BookingResponse getBooking() {
        return booking;
    }
}
