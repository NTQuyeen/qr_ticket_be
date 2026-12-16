package com.example.qrticket.service;

import com.example.qrticket.dto.event.EventResponse;
import com.example.qrticket.repository.EventRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class AdminEventService {

    private final EventRepository eventRepository;

    public AdminEventService(EventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    // Admin xem toàn bộ sự kiện trong hệ thống
    public List<EventResponse> getAllEvents() {

        return eventRepository
                .findAllByOrderByCreatedAtDesc()
                .stream()
                .map(EventResponse::fromEntity)
                .toList();
    }
}