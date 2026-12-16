package com.example.qrticket.controller;

import com.example.qrticket.dto.checkin.CheckInRequest;
import com.example.qrticket.dto.checkin.CheckInResponse;
import com.example.qrticket.service.CheckInHistoryService;
import com.example.qrticket.service.CheckInService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.example.qrticket.dto.checkin.CheckInHistoryResponse;
import java.util.List;

@RestController
@RequestMapping("/api/organizer/check-ins")
@SecurityRequirement(name = "bearerAuth")
public class CheckInController {
    private final CheckInHistoryService checkInHistoryService;

    private final CheckInService checkInService;

    public CheckInController(
            CheckInService checkInService,
            CheckInHistoryService checkInHistoryService) {
        this.checkInService = checkInService;
        this.checkInHistoryService = checkInHistoryService;
    }

    @PostMapping
    public ResponseEntity<CheckInResponse> checkIn(
            @Valid @RequestBody CheckInRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(
                checkInService.checkIn(
                        authentication.getName(),
                        request));
    }

    @GetMapping
    public ResponseEntity<List<CheckInHistoryResponse>> getHistory(
            @RequestParam Long eventId,
            Authentication authentication) {
        return ResponseEntity.ok(
                checkInHistoryService.getHistory(
                        authentication.getName(),
                        eventId));
    }
}