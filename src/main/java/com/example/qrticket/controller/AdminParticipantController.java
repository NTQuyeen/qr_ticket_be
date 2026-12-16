package com.example.qrticket.controller;

import com.example.qrticket.dto.admin.AdminUserResponse;
import com.example.qrticket.dto.admin.UpdateParticipantRequest;
import com.example.qrticket.service.AdminParticipantService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/participants")
@SecurityRequirement(name = "bearerAuth")
public class AdminParticipantController {

    private final AdminParticipantService service;

    public AdminParticipantController(AdminParticipantService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<AdminUserResponse>> findAll() {
        return ResponseEntity.ok(service.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<AdminUserResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(service.findById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<AdminUserResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateParticipantRequest request) {
        return ResponseEntity.ok(service.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deactivate(@PathVariable Long id) {
        service.deactivate(id);
        return ResponseEntity.noContent().build();
    }
}