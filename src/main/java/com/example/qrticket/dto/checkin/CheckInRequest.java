package com.example.qrticket.dto.checkin;

import jakarta.validation.constraints.NotBlank;

public class CheckInRequest {

    @NotBlank(message = "QR token is required")
    private String qrToken;

    public CheckInRequest() {
    }

    public String getQrToken() {
        return qrToken;
    }

    public void setQrToken(String qrToken) {
        this.qrToken = qrToken;
    }
}