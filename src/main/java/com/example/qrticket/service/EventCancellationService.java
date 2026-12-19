package com.example.qrticket.service;

import com.example.qrticket.entity.*;
import com.example.qrticket.repository.BookingRepository;
import com.example.qrticket.repository.EventRepository;
import com.example.qrticket.repository.TicketRepository;
import com.example.qrticket.repository.TicketTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class EventCancellationService {

    private final EventRepository eventRepository;
    private final TicketRepository ticketRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final BookingRepository bookingRepository;

    public EventCancellationService(
            EventRepository eventRepository,
            TicketRepository ticketRepository,
            TicketTypeRepository ticketTypeRepository,
            BookingRepository bookingRepository) {
        this.eventRepository = eventRepository;
        this.ticketRepository = ticketRepository;
        this.ticketTypeRepository = ticketTypeRepository;
        this.bookingRepository = bookingRepository;
    }

    @Transactional
    public Event cancelPublishedEvent(Event event) {
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new IllegalStateException("Only PUBLISHED events can be cancelled");
        }

        LocalDateTime now = LocalDateTime.now();

        event.setStatus(EventStatus.CANCELLED);
        event.setUpdatedAt(now);
        Event savedEvent = eventRepository.save(event);

        // Cancel all remaining VALID tickets belonging to this event
        List<Ticket> validTickets = ticketRepository.findByEventIdAndStatus(
                event.getId(),
                TicketStatus.VALID);

        if (validTickets.isEmpty()) {
            return savedEvent;
        }

        Map<Long, Integer> cancelledCountByTicketType = new HashMap<>();
        Map<Long, Booking> affectedBookings = new LinkedHashMap<>();

        for (Ticket ticket : validTickets) {
            ticket.setStatus(TicketStatus.CANCELLED);

            BookingItem item = ticket.getBookingItem();
            if (item != null) {
                if (item.getTicketType() != null && item.getTicketType().getId() != null) {
                    cancelledCountByTicketType.merge(item.getTicketType().getId(), 1, Integer::sum);
                }
                if (item.getBooking() != null && item.getBooking().getId() != null) {
                    affectedBookings.putIfAbsent(item.getBooking().getId(), item.getBooking());
                }
            }
        }

        ticketRepository.saveAll(validTickets);

        // Restore soldQuantity for affected ticket types
        List<TicketType> ticketTypes = ticketTypeRepository.findByEventId(event.getId());
        for (TicketType ticketType : ticketTypes) {
            int cancelledCount = cancelledCountByTicketType.getOrDefault(ticketType.getId(), 0);
            if (cancelledCount > 0) {
                int currentSold = ticketType.getSoldQuantity() != null ? ticketType.getSoldQuantity() : 0;
                ticketType.setSoldQuantity(Math.max(0, currentSold - cancelledCount));
                ticketType.setUpdatedAt(now);
                ticketTypeRepository.save(ticketType);
            }
        }

        // Cancel affected bookings that have no USED tickets
        for (Booking booking : affectedBookings.values()) {
            if (booking.getStatus() == BookingStatus.CANCELLED) {
                continue;
            }
            boolean hasUsedTicket = ticketRepository.existsByBookingItemBookingIdAndStatus(
                    booking.getId(),
                    TicketStatus.USED);
            if (!hasUsedTicket) {
                booking.setStatus(BookingStatus.CANCELLED);
                booking.setUpdatedAt(now);
                bookingRepository.save(booking);
            }
        }

        return savedEvent;
    }
}
