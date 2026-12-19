package com.example.qrticket.controller;

import com.example.qrticket.dto.event.EventResponse;
import com.example.qrticket.service.AdminEventService;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/events")
@SecurityRequirement(name = "bearerAuth")
public class AdminEventController {

    private final AdminEventService adminEventService;

    public AdminEventController(
            AdminEventService adminEventService
    ) {
        this.adminEventService = adminEventService;
    }

    // Admin lấy toàn bộ danh sách sự kiện
    @GetMapping
    public ResponseEntity<List<EventResponse>> getAllEvents() {

        return ResponseEntity.ok(
                adminEventService.getAllEvents()
        );
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<EventResponse> cancelEvent(@PathVariable Long id) {
        return ResponseEntity.ok(adminEventService.cancelEvent(id));
    }
}