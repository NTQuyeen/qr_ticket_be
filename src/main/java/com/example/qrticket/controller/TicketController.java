package com.example.qrticket.controller;

import com.example.qrticket.dto.booking.TicketResponse;
import com.example.qrticket.service.TicketService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tickets")
@SecurityRequirement(name = "bearerAuth")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @GetMapping
    public ResponseEntity<List<TicketResponse>> findMyTickets(
            @RequestParam(required = false) String status,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                ticketService.findMyTickets(authentication.getName(), status)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<TicketResponse> findMyTicket(
            @PathVariable Long id,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                ticketService.findMyTicket(
                        id,
                        authentication.getName()
                )
        );
    }
}