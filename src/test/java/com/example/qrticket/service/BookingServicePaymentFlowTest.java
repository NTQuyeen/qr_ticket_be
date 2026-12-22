package com.example.qrticket.service;

import com.example.qrticket.dto.booking.BookingItemRequest;
import com.example.qrticket.dto.booking.BookingRequest;
import com.example.qrticket.dto.booking.BookingResponse;
import com.example.qrticket.entity.*;
import com.example.qrticket.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServicePaymentFlowTest {

    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private BookingItemRepository bookingItemRepository;
    @Mock
    private TicketTypeRepository ticketTypeRepository;
    @Mock
    private TicketRepository ticketRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PaymentRepository paymentRepository;

    private BookingService bookingService;

    private User participant;
    private Event publishedEvent;

    @BeforeEach
    void setUp() {
        bookingService = new BookingService(
                bookingRepository,
                bookingItemRepository,
                ticketTypeRepository,
                ticketRepository,
                userRepository,
                paymentRepository,
                10L);

        participant = new User();
        participant.setId(1L);
        participant.setEmail("buyer@example.com");
        participant.setRole(Role.PARTICIPANT);
        participant.setActive(true);

        publishedEvent = new Event();
        publishedEvent.setId(10L);
        publishedEvent.setTitle("Music Festival");
        publishedEvent.setStatus(EventStatus.PUBLISHED);
        publishedEvent.setStartTime(LocalDateTime.now().plusDays(5));
        publishedEvent.setEndTime(LocalDateTime.now().plusDays(5).plusHours(3));
    }

    @Test
    void create_freeBooking_confirmsImmediatelyAndGeneratesTickets() {
        TicketType freeTicketType = new TicketType();
        freeTicketType.setId(100L);
        freeTicketType.setName("Free Pass");
        freeTicketType.setEvent(publishedEvent);
        freeTicketType.setPrice(BigDecimal.ZERO);
        freeTicketType.setQuantity(50);
        freeTicketType.setSoldQuantity(0);

        BookingItemRequest itemReq = new BookingItemRequest();
        itemReq.setTicketTypeId(100L);
        itemReq.setQuantity(2);

        BookingRequest request = new BookingRequest();
        request.setItems(List.of(itemReq));

        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(participant));
        when(ticketTypeRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(freeTicketType));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            if (b.getId() == null) b.setId(500L);
            return b;
        });
        when(bookingItemRepository.save(any(BookingItem.class))).thenAnswer(inv -> {
            BookingItem bi = inv.getArgument(0);
            if (bi.getId() == null) bi.setId(600L);
            return bi;
        });
        when(bookingItemRepository.findByBookingId(500L)).thenReturn(List.of());
        when(paymentRepository.findTopByBookingIdOrderByCreatedAtDesc(500L)).thenReturn(Optional.empty());

        BookingResponse response = bookingService.create("buyer@example.com", request);

        assertEquals("CONFIRMED", response.getStatus());
        assertNull(response.getExpiresAt());
        assertEquals(2, freeTicketType.getSoldQuantity());
        verify(ticketRepository, times(2)).save(any(Ticket.class));
    }

    @Test
    void create_paidBooking_createsPendingBookingWithExpiryAndNoTickets() {
        TicketType paidTicketType = new TicketType();
        paidTicketType.setId(101L);
        paidTicketType.setName("VIP");
        paidTicketType.setEvent(publishedEvent);
        paidTicketType.setPrice(new BigDecimal("250000"));
        paidTicketType.setQuantity(50);
        paidTicketType.setSoldQuantity(0);

        BookingItemRequest itemReq = new BookingItemRequest();
        itemReq.setTicketTypeId(101L);
        itemReq.setQuantity(2);

        BookingRequest request = new BookingRequest();
        request.setItems(List.of(itemReq));

        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(participant));
        when(ticketTypeRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(paidTicketType));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            if (b.getId() == null) b.setId(501L);
            return b;
        });
        when(bookingItemRepository.save(any(BookingItem.class))).thenAnswer(inv -> {
            BookingItem bi = inv.getArgument(0);
            if (bi.getId() == null) bi.setId(601L);
            return bi;
        });
        when(bookingItemRepository.findByBookingId(501L)).thenReturn(List.of());
        when(paymentRepository.findTopByBookingIdOrderByCreatedAtDesc(501L)).thenReturn(Optional.empty());

        BookingResponse response = bookingService.create("buyer@example.com", request);

        assertEquals("PENDING", response.getStatus());
        assertNotNull(response.getExpiresAt());
        assertTrue(response.getExpiresAt().isAfter(response.getBookedAt()));
        assertEquals(new BigDecimal("500000"), response.getTotalAmount());
        assertEquals(2, paidTicketType.getSoldQuantity());
        verify(ticketRepository, never()).save(any(Ticket.class));
    }
}
