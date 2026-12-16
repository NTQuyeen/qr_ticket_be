package com.example.qrticket.controller;

import com.example.qrticket.dto.event.EventResponse;
import com.example.qrticket.service.FavoriteService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/favorites")
@SecurityRequirement(name = "bearerAuth")
public class FavoriteController {

    private final FavoriteService favoriteService;

    public FavoriteController(FavoriteService favoriteService) {
        this.favoriteService = favoriteService;
    }

    @GetMapping
    public ResponseEntity<List<EventResponse>> findMyFavorites(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                favoriteService.findMyFavorites(authentication.getName())
        );
    }

    @PostMapping("/{eventId}")
    public ResponseEntity<Void> addFavorite(
            @PathVariable Long eventId,
            Authentication authentication
    ) {
        favoriteService.addFavorite(authentication.getName(), eventId);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{eventId}")
    public ResponseEntity<Void> removeFavorite(
            @PathVariable Long eventId,
            Authentication authentication
    ) {
        favoriteService.removeFavorite(authentication.getName(), eventId);
        return ResponseEntity.noContent().build();
    }
}