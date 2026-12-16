package com.example.qrticket.controller;

import com.example.qrticket.dto.admin.AdminUserResponse;
import com.example.qrticket.dto.admin.CreateOrganizerRequest;
import com.example.qrticket.dto.admin.UpdateOrganizerRequest;
import com.example.qrticket.dto.user.UserResponse;
import com.example.qrticket.entity.User;
import com.example.qrticket.service.AdminOrganizerService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/organizers")
@SecurityRequirement(name = "bearerAuth")
public class AdminOrganizerController {

    private final AdminOrganizerService service;

    public AdminOrganizerController(AdminOrganizerService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<UserResponse> create(
            @Valid @RequestBody CreateOrganizerRequest request) {
        User organizer = service.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(UserResponse.fromUser(organizer));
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
            @Valid @RequestBody UpdateOrganizerRequest request) {
        return ResponseEntity.ok(service.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deactivate(@PathVariable Long id) {
        service.deactivate(id);
        return ResponseEntity.noContent().build();
    }
}