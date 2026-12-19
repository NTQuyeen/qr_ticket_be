package com.example.qrticket.service;

import com.example.qrticket.dto.event.EventResponse;
import com.example.qrticket.entity.Event;
import com.example.qrticket.exception.EventNotFoundException;
import com.example.qrticket.repository.EventRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AdminEventService {

    private final EventRepository eventRepository;
    private final EventCancellationService eventCancellationService;

    public AdminEventService(
            EventRepository eventRepository,
            EventCancellationService eventCancellationService) {
        this.eventRepository = eventRepository;
        this.eventCancellationService = eventCancellationService;
    }

    @Transactional(readOnly = true)
    public List<EventResponse> getAllEvents() {
        return eventRepository
                .findAllByOrderByCreatedAtDesc()
                .stream()
                .map(EventResponse::fromEntity)
                .toList();
    }

    @Transactional
    public EventResponse cancelEvent(Long eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(
                        "Event not found with id: " + eventId));

        Event cancelled = eventCancellationService.cancelPublishedEvent(event);
        return EventResponse.fromEntity(cancelled);
    }
}
