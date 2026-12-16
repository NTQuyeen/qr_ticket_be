
package com.example.qrticket.controller;

import com.example.qrticket.dto.event.EventRequest;
import com.example.qrticket.dto.event.EventResponse;
import com.example.qrticket.dto.event.OrganizerEventStatisticsResponse;
import com.example.qrticket.dto.event.OrganizerEventAttendeeResponse;
import com.example.qrticket.entity.Event;
import com.example.qrticket.service.EventService;
import com.example.qrticket.service.OrganizerEventStatisticsService;
import com.example.qrticket.service.OrganizerEventAttendeeService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/organizer/events")
@SecurityRequirement(name = "bearerAuth")
public class EventController {

    private final EventService eventService;
    private final OrganizerEventStatisticsService statisticsService;
    private final OrganizerEventAttendeeService attendeeService;

    public EventController(
            EventService eventService,
            OrganizerEventStatisticsService statisticsService,
            OrganizerEventAttendeeService attendeeService
    ) {
        this.eventService = eventService;
        this.statisticsService = statisticsService;
        this.attendeeService = attendeeService;
    }

    @PostMapping
    public ResponseEntity<EventResponse> create(
            @Valid @RequestBody EventRequest request,
            Authentication authentication
    ) {
        Event event = eventService.create(
                authentication.getName(),
                request
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(EventResponse.fromEntity(event));
    }

    @GetMapping
    public ResponseEntity<List<EventResponse>> findMyEvents(
            Authentication authentication
    ) {
        List<EventResponse> events = eventService
                .findMyEvents(authentication.getName())
                .stream()
                .map(EventResponse::fromEntity)
                .toList();

        return ResponseEntity.ok(events);
    }

    @GetMapping("/{id}")
    public ResponseEntity<EventResponse> findById(
            @PathVariable Long id,
            Authentication authentication
    ) {
        Event event = eventService.findMyEvent(
                id,
                authentication.getName()
        );

        return ResponseEntity.ok(EventResponse.fromEntity(event));
    }

    @PutMapping("/{id}")
    public ResponseEntity<EventResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody EventRequest request,
            Authentication authentication
    ) {
        Event event = eventService.update(
                id,
                authentication.getName(),
                request
        );

        return ResponseEntity.ok(EventResponse.fromEntity(event));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            Authentication authentication
    ) {
        eventService.delete(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/publish")
    public ResponseEntity<EventResponse> publish(
            @PathVariable Long id,
            Authentication authentication
    ) {
        Event event = eventService.publish(
                id,
                authentication.getName()
        );

        return ResponseEntity.ok(EventResponse.fromEntity(event));
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<EventResponse> cancel(
            @PathVariable Long id,
            Authentication authentication
    ) {
        Event event = eventService.cancel(
                id,
                authentication.getName()
        );

        return ResponseEntity.ok(EventResponse.fromEntity(event));
    }

    // Thống kê sự kiện
    @GetMapping("/{id}/statistics")
    public ResponseEntity<OrganizerEventStatisticsResponse> getStatistics(
            @PathVariable Long id,
            Authentication authentication
    ) {
        OrganizerEventStatisticsResponse response =
                statisticsService.getStatistics(
                        id,
                        authentication.getName()
                );

        return ResponseEntity.ok(response);
    }

    // Danh sách người tham dự
    @GetMapping("/{id}/attendees")
    public ResponseEntity<List<OrganizerEventAttendeeResponse>> getAttendees(
            @PathVariable Long id,
            Authentication authentication
    ) {
        List<OrganizerEventAttendeeResponse> response =
                attendeeService.getAttendees(
                        id,
                        authentication.getName()
                );

        return ResponseEntity.ok(response);
    }
}
