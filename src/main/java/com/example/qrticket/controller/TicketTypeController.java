package com.example.qrticket.controller;

import com.example.qrticket.dto.tickettype.TicketTypeRequest;
import com.example.qrticket.dto.tickettype.TicketTypeResponse;
import com.example.qrticket.entity.TicketType;
import com.example.qrticket.service.TicketTypeService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/organizer/events/{eventId}/ticket-types")
@SecurityRequirement(name = "bearerAuth")
public class TicketTypeController {

    private final TicketTypeService ticketTypeService;

    public TicketTypeController(
            TicketTypeService ticketTypeService
    ) {
        this.ticketTypeService = ticketTypeService;
    }

    @PostMapping
    public ResponseEntity<TicketTypeResponse> create(
            @PathVariable Long eventId,
            @Valid @RequestBody TicketTypeRequest request,
            Authentication authentication
    ) {

        TicketType ticketType =
                ticketTypeService.create(
                        eventId,
                        authentication.getName(),
                        request
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(
                        TicketTypeResponse.fromEntity(
                                ticketType
                        )
                );
    }

    @GetMapping
    public ResponseEntity<List<TicketTypeResponse>> findByEvent(
            @PathVariable Long eventId,
            Authentication authentication
    ) {

        List<TicketTypeResponse> result =
                ticketTypeService
                        .findByEvent(
                                eventId,
                                authentication.getName()
                        )
                        .stream()
                        .map(TicketTypeResponse::fromEntity)
                        .toList();

        return ResponseEntity.ok(result);
    }

    @GetMapping("/{ticketTypeId}")
    public ResponseEntity<TicketTypeResponse> findById(
            @PathVariable Long eventId,
            @PathVariable Long ticketTypeId,
            Authentication authentication
    ) {

        TicketType ticketType =
                ticketTypeService.findById(
                        eventId,
                        ticketTypeId,
                        authentication.getName()
                );

        return ResponseEntity.ok(
                TicketTypeResponse.fromEntity(ticketType)
        );
    }

    @PutMapping("/{ticketTypeId}")
    public ResponseEntity<TicketTypeResponse> update(
            @PathVariable Long eventId,
            @PathVariable Long ticketTypeId,
            @Valid @RequestBody TicketTypeRequest request,
            Authentication authentication
    ) {

        TicketType ticketType =
                ticketTypeService.update(
                        eventId,
                        ticketTypeId,
                        authentication.getName(),
                        request
                );

        return ResponseEntity.ok(
                TicketTypeResponse.fromEntity(ticketType)
        );
    }

    @DeleteMapping("/{ticketTypeId}")
    public ResponseEntity<Void> delete(
            @PathVariable Long eventId,
            @PathVariable Long ticketTypeId,
            Authentication authentication
    ) {

        ticketTypeService.delete(
                eventId,
                ticketTypeId,
                authentication.getName()
        );

        return ResponseEntity.noContent().build();
    }
}