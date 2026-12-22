package com.example.qrticket.service;

import com.example.qrticket.entity.*;
import com.example.qrticket.repository.BookingItemRepository;
import com.example.qrticket.repository.BookingRepository;
import com.example.qrticket.repository.EventRepository;
import com.example.qrticket.repository.PaymentRepository;
import com.example.qrticket.repository.TicketRepository;
import com.example.qrticket.repository.TicketTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EventCancellationServiceTest {

    @Mock
    private EventRepository eventRepository;

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private TicketTypeRepository ticketTypeRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private BookingItemRepository bookingItemRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @InjectMocks
    private EventCancellationService eventCancellationService;

    private Event publishedEvent;
    private TicketType ticketType;
    private Booking booking;
    private Ticket validTicket1;
    private Ticket validTicket2;

    @BeforeEach
    void setUp() {
        publishedEvent = new Event();
        publishedEvent.setId(10L);
        publishedEvent.setTitle("Tech Conference");
        publishedEvent.setStatus(EventStatus.PUBLISHED);

        ticketType = new TicketType();
        ticketType.setId(20L);
        ticketType.setName("Standard");
        ticketType.setEvent(publishedEvent);
        ticketType.setQuantity(100);
        ticketType.setSoldQuantity(2);

        booking = new Booking();
        booking.setId(30L);
        booking.setBookingCode("BK-100");
        booking.setStatus(BookingStatus.CONFIRMED);

        BookingItem item = new BookingItem();
        item.setId(40L);
        item.setBooking(booking);
        item.setTicketType(ticketType);
        item.setQuantity(2);

        validTicket1 = new Ticket();
        validTicket1.setId(50L);
        validTicket1.setStatus(TicketStatus.VALID);
        validTicket1.setBookingItem(item);

        validTicket2 = new Ticket();
        validTicket2.setId(51L);
        validTicket2.setStatus(TicketStatus.VALID);
        validTicket2.setBookingItem(item);
    }

    @Test
    void cancelPublishedEvent_cascadesTicketsBookingsAndSoldQuantity() {
        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ticketRepository.findByEventIdAndStatus(10L, TicketStatus.VALID))
                .thenReturn(List.of(validTicket1, validTicket2));
        when(ticketTypeRepository.findByEventId(10L)).thenReturn(List.of(ticketType));
        when(ticketRepository.existsByBookingItemBookingIdAndStatus(30L, TicketStatus.USED))
                .thenReturn(false);

        Event result = eventCancellationService.cancelPublishedEvent(publishedEvent);

        assertEquals(EventStatus.CANCELLED, result.getStatus());
        assertEquals(TicketStatus.CANCELLED, validTicket1.getStatus());
        assertEquals(TicketStatus.CANCELLED, validTicket2.getStatus());
        assertEquals(0, ticketType.getSoldQuantity());
        assertEquals(BookingStatus.CANCELLED, booking.getStatus());

        verify(ticketRepository).saveAll(List.of(validTicket1, validTicket2));
        verify(ticketTypeRepository).save(ticketType);
        verify(bookingRepository).save(booking);
    }

    @Test
    void cancelPublishedEvent_preservesBookingWhenItHasUsedTicket() {
        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ticketRepository.findByEventIdAndStatus(10L, TicketStatus.VALID))
                .thenReturn(List.of(validTicket1));
        when(ticketTypeRepository.findByEventId(10L)).thenReturn(List.of(ticketType));
        when(ticketRepository.existsByBookingItemBookingIdAndStatus(30L, TicketStatus.USED))
                .thenReturn(true);

        Event result = eventCancellationService.cancelPublishedEvent(publishedEvent);

        assertEquals(EventStatus.CANCELLED, result.getStatus());
        assertEquals(TicketStatus.CANCELLED, validTicket1.getStatus());
        assertEquals(1, ticketType.getSoldQuantity());
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void cancelPublishedEvent_succeedsWhenNoValidTicketsExist() {
        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ticketRepository.findByEventIdAndStatus(10L, TicketStatus.VALID))
                .thenReturn(List.of());
        when(bookingRepository.findPendingBookingsByEventId(10L, BookingStatus.PENDING))
                .thenReturn(List.of());

        Event result = eventCancellationService.cancelPublishedEvent(publishedEvent);

        assertEquals(EventStatus.CANCELLED, result.getStatus());
        verify(ticketRepository, never()).saveAll(any());
        verifyNoInteractions(ticketTypeRepository);
    }

    @Test
    void cancelPublishedEvent_alsoCancelsPendingBookingsAndRestoresInventory() {
        Booking pendingBooking = new Booking();
        pendingBooking.setId(31L);
        pendingBooking.setStatus(BookingStatus.PENDING);

        BookingItem pendingItem = new BookingItem();
        pendingItem.setId(41L);
        pendingItem.setBooking(pendingBooking);
        pendingItem.setTicketType(ticketType);
        pendingItem.setQuantity(2);

        Payment pendingPayment = new Payment();
        pendingPayment.setId(61L);
        pendingPayment.setBooking(pendingBooking);
        pendingPayment.setStatus(PaymentStatus.PENDING);

        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ticketRepository.findByEventIdAndStatus(10L, TicketStatus.VALID))
                .thenReturn(List.of());
        when(bookingRepository.findPendingBookingsByEventId(10L, BookingStatus.PENDING))
                .thenReturn(List.of(pendingBooking));
        when(bookingItemRepository.findByBookingId(31L))
                .thenReturn(List.of(pendingItem));
        when(paymentRepository.findByBookingIdAndStatus(31L, PaymentStatus.PENDING))
                .thenReturn(List.of(pendingPayment));
        when(ticketTypeRepository.findByEventId(10L)).thenReturn(List.of(ticketType));

        Event result = eventCancellationService.cancelPublishedEvent(publishedEvent);

        assertEquals(EventStatus.CANCELLED, result.getStatus());
        assertEquals(BookingStatus.CANCELLED, pendingBooking.getStatus());
        assertEquals(PaymentStatus.CANCELLED, pendingPayment.getStatus());
        assertEquals(0, ticketType.getSoldQuantity());
        verify(bookingRepository).save(pendingBooking);
        verify(ticketTypeRepository).save(ticketType);
    }

    @Test
    void cancelPublishedEvent_throwsWhenEventIsNotPublished() {
        publishedEvent.setStatus(EventStatus.DRAFT);

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> eventCancellationService.cancelPublishedEvent(publishedEvent));

        assertEquals("Only PUBLISHED events can be cancelled", ex.getMessage());
        verifyNoInteractions(eventRepository, ticketRepository, ticketTypeRepository, bookingRepository);
    }
}
