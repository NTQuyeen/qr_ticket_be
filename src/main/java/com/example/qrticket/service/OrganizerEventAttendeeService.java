package com.example.qrticket.service;

import com.example.qrticket.dto.event.OrganizerEventAttendeeResponse;
import com.example.qrticket.entity.Event;
import com.example.qrticket.entity.Ticket;
import com.example.qrticket.entity.TicketStatus;
import com.example.qrticket.exception.EventNotFoundException;
import com.example.qrticket.repository.EventRepository;
import com.example.qrticket.repository.TicketRepository;
import com.example.qrticket.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class OrganizerEventAttendeeService {

    private final EventRepository eventRepository;
    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;

    public OrganizerEventAttendeeService(
            EventRepository eventRepository,
            TicketRepository ticketRepository,
            UserRepository userRepository
    ) {
        this.eventRepository = eventRepository;
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<OrganizerEventAttendeeResponse> getAttendees(
            Long eventId,
            String organizerEmail
    ) {
        var organizer = userRepository.findByEmail(organizerEmail)
                .orElseThrow(() ->
                        new IllegalArgumentException("Organizer not found"));

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() ->
                        new EventNotFoundException("Event not found with id: " + eventId));

        if (!event.getOrganizer().getId().equals(organizer.getId())) {
            throw new AccessDeniedException("You do not have permission to view attendees for this event");
        }

        List<Ticket> tickets =
                ticketRepository.findAttendeeTicketsByEventId(event.getId());

        /*
         * Gom các vé theo booking và loại vé.
         * Một booking mua 3 vé cùng loại sẽ thành một dòng,
         * với quantity = 3.
         */
        Map<String, AttendeeGroup> groups = new LinkedHashMap<>();

        for (Ticket ticket : tickets) {
            var bookingItem = ticket.getBookingItem();
            var booking = bookingItem.getBooking();
            var user = booking.getUser();
            var ticketType = bookingItem.getTicketType();

            String key = booking.getId() + "-" + ticketType.getId();

            AttendeeGroup group = groups.computeIfAbsent(
                    key,
                    ignored -> new AttendeeGroup(
                            booking.getId(),
                            booking.getBookingCode(),
                            user.getName(),
                            user.getEmail(),
                            ticketType.getName()
                    )
            );

            group.quantity++;

            if (ticket.getStatus() == TicketStatus.USED) {
                group.checkedInTickets++;
            } else if (ticket.getStatus() == TicketStatus.CANCELLED) {
                group.cancelledTickets++;
            } else if (ticket.getStatus() == TicketStatus.VALID) {
                group.notCheckedInTickets++;
            }
        }

        List<OrganizerEventAttendeeResponse> result = new ArrayList<>();

        for (AttendeeGroup group : groups.values()) {
            result.add(new OrganizerEventAttendeeResponse(
                    group.bookingId,
                    group.bookingCode,
                    group.name,
                    group.email,
                    group.ticketTypeName,
                    group.quantity,
                    group.checkedInTickets,
                    group.notCheckedInTickets,
                    group.cancelledTickets
            ));
        }

        return result;
    }

    private static class AttendeeGroup {
        private final Long bookingId;
        private final String bookingCode;
        private final String name;
        private final String email;
        private final String ticketTypeName;

        private int quantity;
        private int checkedInTickets;
        private int notCheckedInTickets;
        private int cancelledTickets;

        private AttendeeGroup(
                Long bookingId,
                String bookingCode,
                String name,
                String email,
                String ticketTypeName
        ) {
            this.bookingId = bookingId;
            this.bookingCode = bookingCode;
            this.name = name;
            this.email = email;
            this.ticketTypeName = ticketTypeName;
        }
    }
}