package com.example.qrticket.controller;

import com.example.qrticket.dto.booking.BookingRequest;
import com.example.qrticket.dto.booking.BookingResponse;
import com.example.qrticket.service.BookingService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/bookings")
@SecurityRequirement(name = "bearerAuth")
public class BookingController {

        private final BookingService bookingService;

        public BookingController(
                        BookingService bookingService) {
                this.bookingService = bookingService;
        }

        @PostMapping
        public ResponseEntity<BookingResponse> create(
                        @Valid @RequestBody BookingRequest request,
                        Authentication authentication) {

                BookingResponse response = bookingService.create(
                                authentication.getName(),
                                request);

                return ResponseEntity
                                .status(HttpStatus.CREATED)
                                .body(response);
        }

        @GetMapping
        public ResponseEntity<List<BookingResponse>> findMyBookings(
                        Authentication authentication) {

                return ResponseEntity.ok(
                                bookingService.findMyBookings(
                                                authentication.getName()));
        }

        @GetMapping("/{id}")
        public ResponseEntity<BookingResponse> findMyBooking(
                        @PathVariable Long id,
                        Authentication authentication) {

                return ResponseEntity.ok(
                                bookingService.findMyBooking(
                                                id,
                                                authentication.getName()));
        }

        @PatchMapping("/{id}/cancel")
        public ResponseEntity<Void> cancelBooking(
                        @PathVariable Long id,
                        Authentication authentication) {
                bookingService.cancelBooking(
                                id,
                                authentication.getName());

                return ResponseEntity.noContent().build();
        }
}