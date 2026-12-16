package com.example.qrticket.controller;

import com.example.qrticket.dto.event.EventResponse;
import com.example.qrticket.dto.tickettype.TicketTypeResponse;
import com.example.qrticket.entity.Event;
import com.example.qrticket.entity.EventStatus;
import com.example.qrticket.exception.EventNotFoundException;
import com.example.qrticket.repository.EventRepository;
import com.example.qrticket.repository.TicketTypeRepository;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/events")
public class PublicEventController {

        private final EventRepository eventRepository;
        private final TicketTypeRepository ticketTypeRepository;

        public PublicEventController(
                        EventRepository eventRepository,
                        TicketTypeRepository ticketTypeRepository

        ) {
                this.eventRepository = eventRepository;
                this.ticketTypeRepository = ticketTypeRepository;
        }

        @GetMapping
        public ResponseEntity<List<EventResponse>> findPublishedEvents(
                        @RequestParam(required = false) String keyword,
                        @RequestParam(required = false) Long categoryId) {

                String normalizedKeyword = (keyword == null || keyword.isBlank())
                                ? null
                                : keyword.trim();

                List<EventResponse> events = eventRepository
                                .searchPublishedEvents(
                                                EventStatus.PUBLISHED,
                                                normalizedKeyword,
                                                categoryId)
                                .stream()
                                .map(EventResponse::fromEntity)
                                .toList();

                return ResponseEntity.ok(events);
        }

        @GetMapping("/{id}")
        public ResponseEntity<EventResponse> findPublishedEvent(
                        @PathVariable Long id) {

                Event event = eventRepository.findById(id)
                                .orElseThrow(() -> new EventNotFoundException(
                                                "Event not found with id: " + id));

                if (event.getStatus() != EventStatus.PUBLISHED) {
                        throw new EventNotFoundException(
                                        "Event is not available");
                }

                return ResponseEntity.ok(
                                EventResponse.fromEntity(event));
        }

        @GetMapping("/category/{categoryId}")
        public ResponseEntity<List<EventResponse>> findByCategory(
                        @PathVariable Long categoryId) {

                List<EventResponse> events = eventRepository
                                .findByCategoryId(categoryId)
                                .stream()
                                .filter(event -> event.getStatus() == EventStatus.PUBLISHED)
                                .map(EventResponse::fromEntity)
                                .toList();

                return ResponseEntity.ok(events);
        }

        @GetMapping("/{id}/ticket-types")
        public ResponseEntity<List<TicketTypeResponse>> findTicketTypes(
                        @PathVariable Long id) {
                Event event = eventRepository.findById(id)
                                .orElseThrow(() -> new ResponseStatusException(
                                                HttpStatus.NOT_FOUND,
                                                "Event not found with id: " + id));

                if (event.getStatus() != EventStatus.PUBLISHED) {
                        throw new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Event is not available");
                }

                List<TicketTypeResponse> ticketTypes = ticketTypeRepository
                                .findByEventId(id)
                                .stream()
                                .map(TicketTypeResponse::fromEntity)
                                .toList();

                return ResponseEntity.ok(ticketTypes);
        }
}