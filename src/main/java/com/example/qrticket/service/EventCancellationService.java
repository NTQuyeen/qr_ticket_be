package com.example.qrticket.service;

import com.example.qrticket.entity.*;
import com.example.qrticket.repository.BookingItemRepository;
import com.example.qrticket.repository.BookingRepository;
import com.example.qrticket.repository.EventRepository;
import com.example.qrticket.repository.PaymentRepository;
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
    private final BookingItemRepository bookingItemRepository;
    private final PaymentRepository paymentRepository;

    public EventCancellationService(
            EventRepository eventRepository,
            TicketRepository ticketRepository,
            TicketTypeRepository ticketTypeRepository,
            BookingRepository bookingRepository,
            BookingItemRepository bookingItemRepository,
            PaymentRepository paymentRepository) {
        this.eventRepository = eventRepository;
        this.ticketRepository = ticketRepository;
        this.ticketTypeRepository = ticketTypeRepository;
        this.bookingRepository = bookingRepository;
        this.bookingItemRepository = bookingItemRepository;
        this.paymentRepository = paymentRepository;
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

        Map<Long, Integer> releasedCountByTicketType = new HashMap<>();
        Map<Long, Booking> affectedConfirmedBookings = new LinkedHashMap<>();

        // 1. Cancel all remaining VALID tickets belonging to this event
        List<Ticket> validTickets = ticketRepository.findByEventIdAndStatus(
                event.getId(),
                TicketStatus.VALID);

        if (!validTickets.isEmpty()) {
            for (Ticket ticket : validTickets) {
                ticket.setStatus(TicketStatus.CANCELLED);

                BookingItem item = ticket.getBookingItem();
                if (item != null) {
                    if (item.getTicketType() != null && item.getTicketType().getId() != null) {
                        releasedCountByTicketType.merge(item.getTicketType().getId(), 1, Integer::sum);
                    }
                    if (item.getBooking() != null && item.getBooking().getId() != null) {
                        affectedConfirmedBookings.putIfAbsent(item.getBooking().getId(), item.getBooking());
                    }
                }
            }
            ticketRepository.saveAll(validTickets);
        }

        // 2. Also cancel any PENDING bookings (reserved inventory without tickets yet)
        List<Booking> pendingBookings = bookingRepository.findPendingBookingsByEventId(
                event.getId(),
                BookingStatus.PENDING);

        for (Booking pendingBooking : pendingBookings) {
            List<BookingItem> items = bookingItemRepository.findByBookingId(pendingBooking.getId());
            for (BookingItem item : items) {
                if (item.getTicketType() != null && item.getTicketType().getId() != null) {
                    releasedCountByTicketType.merge(
                            item.getTicketType().getId(),
                            item.getQuantity(),
                            Integer::sum);
                }
            }

            List<Payment> pendingPayments = paymentRepository.findByBookingIdAndStatus(
                    pendingBooking.getId(),
                    PaymentStatus.PENDING);
            for (Payment payment : pendingPayments) {
                payment.setStatus(PaymentStatus.CANCELLED);
                payment.setFailureReason("Event was cancelled");
                payment.setUpdatedAt(now);
            }
            if (!pendingPayments.isEmpty()) {
                paymentRepository.saveAll(pendingPayments);
            }

            pendingBooking.setStatus(BookingStatus.CANCELLED);
            pendingBooking.setExpiresAt(null);
            pendingBooking.setUpdatedAt(now);
            bookingRepository.save(pendingBooking);
        }

        // 3. Restore soldQuantity for all affected ticket types
        if (!releasedCountByTicketType.isEmpty()) {
            List<TicketType> ticketTypes = ticketTypeRepository.findByEventId(event.getId());
            for (TicketType ticketType : ticketTypes) {
                int releasedCount = releasedCountByTicketType.getOrDefault(ticketType.getId(), 0);
                if (releasedCount > 0) {
                    int currentSold = ticketType.getSoldQuantity() != null ? ticketType.getSoldQuantity() : 0;
                    ticketType.setSoldQuantity(Math.max(0, currentSold - releasedCount));
                    ticketType.setUpdatedAt(now);
                    ticketTypeRepository.save(ticketType);
                }
            }
        }

        // 4. Cancel affected CONFIRMED bookings that have no USED tickets
        for (Booking booking : affectedConfirmedBookings.values()) {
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
