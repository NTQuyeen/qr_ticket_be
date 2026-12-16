package com.example.qrticket.exception;

public class TicketTypeNotFoundException
        extends RuntimeException {

    public TicketTypeNotFoundException(String message) {
        super(message);
    }
}