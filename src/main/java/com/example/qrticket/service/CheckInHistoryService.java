package com.example.qrticket.service;

import com.example.qrticket.dto.checkin.CheckInHistoryResponse;
import com.example.qrticket.repository.CheckInRepository;
import com.example.qrticket.repository.EventRepository;
import com.example.qrticket.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CheckInHistoryService {

    private final CheckInRepository checkInRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;

    public CheckInHistoryService(
            CheckInRepository checkInRepository,
            EventRepository eventRepository,
            UserRepository userRepository
    ) {
        this.checkInRepository = checkInRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<CheckInHistoryResponse> getHistory(
            String organizerEmail,
            Long eventId
    ) {
        var organizer = userRepository.findByEmail(organizerEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("Organizer not found"));

        if (!organizer.isActive()) {
            throw new AccessDeniedException("Account is inactive");
        }

        // Xác minh sự kiện thuộc Organizer hiện tại.
        eventRepository.findByIdAndOrganizerId(
                eventId,
                organizer.getId()
        ).orElseThrow(() ->
                new AccessDeniedException(
                        "You do not have permission to view this event"
                )
        );

        return checkInRepository
                .findByTicket_BookingItem_TicketType_Event_IdOrderByCheckedInAtDesc(
                        eventId
                )
                .stream()
                .map(CheckInHistoryResponse::new)
                .toList();
    }
}