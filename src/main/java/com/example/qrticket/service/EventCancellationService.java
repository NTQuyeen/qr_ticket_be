package com.example.qrticket.service;

import com.example.qrticket.entity.*;
import com.example.qrticket.exception.EventNotFoundException;
import com.example.qrticket.repository.BookingItemRepository;
import com.example.qrticket.repository.BookingRepository;
import com.example.qrticket.repository.EventRepository;
import com.example.qrticket.repository.PaymentRepository;
import com.example.qrticket.repository.TicketRepository;
import com.example.qrticket.repository.TicketTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
        if (event == null || event.getId() == null) {
            throw new IllegalArgumentException("Event is required");
        }
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new IllegalStateException("Only PUBLISHED events can be cancelled");
        }

        // Lock order: events -> bookings (sorted) -> payments -> ticket_types (sorted) -> tickets
        Event lockedEvent = eventRepository.findByIdForUpdate(event.getId())
                .orElseThrow(() -> new EventNotFoundException("Event not found with id: " + event.getId()));

        if (lockedEvent.getStatus() != EventStatus.PUBLISHED) {
            throw new IllegalStateException("Only PUBLISHED events can be cancelled");
        }

        LocalDateTime now = LocalDateTime.now();

        lockedEvent.setStatus(EventStatus.CANCELLED);
        lockedEvent.setUpdatedAt(now);
        Event savedEvent = eventRepository.save(lockedEvent);

        // Identify candidate affected bookings (PENDING + CONFIRMED with VALID tickets) and lock in ascending ID order
        List<Booking> pendingCandidates = bookingRepository.findPendingBookingsByEventId(
                lockedEvent.getId(),
                BookingStatus.PENDING);
        List<Ticket> initialValidTickets = ticketRepository.findByEventIdAndStatus(
                lockedEvent.getId(),
                TicketStatus.VALID);

        Set<Long> candidateBookingIds = new LinkedHashSet<>();
        for (Booking pending : pendingCandidates) {
            if (pending.getId() != null) {
                candidateBookingIds.add(pending.getId());
            }
        }
        for (Ticket ticket : initialValidTickets) {
            BookingItem item = ticket.getBookingItem();
            if (item != null && item.getBooking() != null && item.getBooking().getId() != null) {
                candidateBookingIds.add(item.getBooking().getId());
            }
        }

        List<Long> sortedBookingIds = new ArrayList<>(candidateBookingIds);
        sortedBookingIds.sort(Comparator.naturalOrder());

        Map<Long, Booking> lockedBookings = new LinkedHashMap<>();
        for (Long bookingId : sortedBookingIds) {
            bookingRepository.findByIdForUpdate(bookingId)
                    .ifPresent(b -> lockedBookings.put(bookingId, b));
        }

        // Lock all ticket types for this event in ascending ID order before updating inventory
        List<TicketType> lockedTicketTypes = !lockedBookings.isEmpty()
                ? ticketTypeRepository.findByEventIdOrderByIdAscForUpdate(lockedEvent.getId())
                : List.of();

        Map<Long, Integer> releasedCountByTicketType = new HashMap<>();
        Map<Long, Booking> affectedConfirmedBookings = new LinkedHashMap<>();

        // 1. Re-fetch VALID tickets after locks are held and cancel them
        List<Ticket> validTickets = initialValidTickets.isEmpty() && lockedBookings.isEmpty()
                ? List.of()
                : ticketRepository.findByEventIdAndStatus(lockedEvent.getId(), TicketStatus.VALID);

        if (!validTickets.isEmpty()) {
            for (Ticket ticket : validTickets) {
                ticket.setStatus(TicketStatus.CANCELLED);

                BookingItem item = ticket.getBookingItem();
                if (item != null) {
                    if (item.getTicketType() != null && item.getTicketType().getId() != null) {
                        releasedCountByTicketType.merge(item.getTicketType().getId(), 1, Integer::sum);
                    }
                    if (item.getBooking() != null && item.getBooking().getId() != null) {
                        Booking lockedBooking = lockedBookings.getOrDefault(
                                item.getBooking().getId(),
                                item.getBooking());
                        affectedConfirmedBookings.putIfAbsent(lockedBooking.getId(), lockedBooking);
                    }
                }
            }
            ticketRepository.saveAll(validTickets);
        }

        // 2. Cancel all locked PENDING bookings (reserved inventory without tickets yet)
        for (Booking pendingBooking : lockedBookings.values()) {
            if (pendingBooking.getStatus() != BookingStatus.PENDING) {
                continue;
            }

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

        // 3. Restore soldQuantity on locked ticket types
        if (!releasedCountByTicketType.isEmpty()) {
            List<TicketType> ticketTypes = !lockedTicketTypes.isEmpty()
                    ? lockedTicketTypes
                    : ticketTypeRepository.findByEventIdOrderByIdAscForUpdate(lockedEvent.getId());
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

        // 4. Cancel affected CONFIRMED bookings that have no USED tickets and flag PAID payments for refund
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

                List<Payment> paidPayments = paymentRepository.findByBookingIdAndStatus(
                        booking.getId(),
                        PaymentStatus.PAID);
                if (!paidPayments.isEmpty()) {
                    for (Payment paidPayment : paidPayments) {
                        paidPayment.setStatus(PaymentStatus.REFUND_PENDING);
                        paidPayment.setFailureReason("Event was cancelled by organizer/admin (pending refund)");
                        paidPayment.setUpdatedAt(now);
                    }
                    paymentRepository.saveAll(paidPayments);
                }
            }
        }

        return savedEvent;
    }
}
