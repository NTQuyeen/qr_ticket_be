package com.example.qrticket.service;

import com.example.qrticket.dto.event.OrganizerEventStatisticsResponse;
import com.example.qrticket.entity.Event;
import com.example.qrticket.entity.TicketStatus;
import com.example.qrticket.repository.EventRepository;
import com.example.qrticket.repository.TicketRepository;
import com.example.qrticket.repository.TicketTypeRepository;
import com.example.qrticket.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrganizerEventStatisticsService {

    private final EventRepository eventRepository;
    private final TicketRepository ticketRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final UserRepository userRepository;

    public OrganizerEventStatisticsService(
            EventRepository eventRepository,
            TicketRepository ticketRepository,
            TicketTypeRepository ticketTypeRepository,
            UserRepository userRepository
    ) {
        this.eventRepository = eventRepository;
        this.ticketRepository = ticketRepository;
        this.ticketTypeRepository = ticketTypeRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public OrganizerEventStatisticsResponse getStatistics(
            Long eventId,
            String organizerEmail
    ) {
        var organizer = userRepository.findByEmail(organizerEmail)
                .orElseThrow(() ->
                        new RuntimeException("Organizer not found"));

        Event event = eventRepository
                .findByIdAndOrganizerId(eventId, organizer.getId())
                .orElseThrow(() ->
                        new RuntimeException(
                                "Event not found or access denied"));

        long totalTickets =
                ticketTypeRepository.countTotalCapacityByEventId(eventId);

        long validTickets = ticketRepository
                .countByEventIdAndStatus(eventId, TicketStatus.VALID);

        long usedTickets = ticketRepository
                .countByEventIdAndStatus(eventId, TicketStatus.USED);

        long cancelledTickets = ticketRepository
                .countByEventIdAndStatus(eventId, TicketStatus.CANCELLED);

        // Vé đã bán không tính vé đã hủy.
        long soldTickets = validTickets + usedTickets;

        long remainingTickets = Math.max(0, totalTickets - soldTickets);

        // Theo quy ước hiện tại: USED là đã check-in, VALID là chưa check-in.
        long checkedInTickets = usedTickets;
        long notCheckedInTickets = validTickets;

        return new OrganizerEventStatisticsResponse(
                event.getId(),
                event.getTitle(),
                totalTickets,
                soldTickets,
                remainingTickets,
                checkedInTickets,
                notCheckedInTickets,
                cancelledTickets
        );
    }
}