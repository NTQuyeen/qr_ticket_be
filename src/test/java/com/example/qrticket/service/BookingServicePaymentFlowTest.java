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

    @Test
    void create_multiEventBooking_throwsIllegalArgumentException() {
        Event otherEvent = new Event();
        otherEvent.setId(20L);
        otherEvent.setTitle("Other Event");
        otherEvent.setStatus(EventStatus.PUBLISHED);
        otherEvent.setStartTime(LocalDateTime.now().plusDays(6));

        TicketType tt1 = new TicketType();
        tt1.setId(101L);
        tt1.setName("VIP");
        tt1.setEvent(publishedEvent);
        tt1.setPrice(new BigDecimal("100000"));
        tt1.setQuantity(50);
        tt1.setSoldQuantity(0);

        TicketType tt2 = new TicketType();
        tt2.setId(102L);
        tt2.setName("Standard");
        tt2.setEvent(otherEvent);
        tt2.setPrice(new BigDecimal("100000"));
        tt2.setQuantity(50);
        tt2.setSoldQuantity(0);

        BookingItemRequest item1 = new BookingItemRequest();
        item1.setTicketTypeId(101L);
        item1.setQuantity(1);
        BookingItemRequest item2 = new BookingItemRequest();
        item2.setTicketTypeId(102L);
        item2.setQuantity(1);

        BookingRequest request = new BookingRequest();
        request.setItems(List.of(item1, item2));

        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(participant));
        when(ticketTypeRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(tt1));
        when(ticketTypeRepository.findByIdForUpdate(102L)).thenReturn(Optional.of(tt2));

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.create("buyer@example.com", request));

        assertTrue(ex.getMessage().contains("same event"));
        verify(bookingRepository, never()).save(any());
    }

    @Test
    void cancelBooking_locksBookingFirstAndMarksPaidPaymentsRefundPending() {
        TicketType ticketType = new TicketType();
        ticketType.setId(101L);
        ticketType.setName("VIP");
        ticketType.setEvent(publishedEvent);
        ticketType.setPrice(new BigDecimal("250000"));
        ticketType.setQuantity(50);
        ticketType.setSoldQuantity(1);

        Booking booking = new Booking();
        booking.setId(501L);
        booking.setUser(participant);
        booking.setStatus(BookingStatus.CONFIRMED);

        BookingItem item = new BookingItem();
        item.setId(601L);
        item.setBooking(booking);
        item.setTicketType(ticketType);
        item.setQuantity(1);

        Ticket ticket = new Ticket();
        ticket.setId(701L);
        ticket.setBookingItem(item);
        ticket.setStatus(TicketStatus.VALID);

        Payment paidPayment = new Payment();
        paidPayment.setId(801L);
        paidPayment.setBooking(booking);
        paidPayment.setStatus(PaymentStatus.PAID);

        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(participant));
        when(bookingRepository.findByIdForUpdate(501L)).thenReturn(Optional.of(booking));
        when(bookingItemRepository.findByBookingId(501L)).thenReturn(List.of(item));
        when(ticketTypeRepository.findByIdForUpdate(101L)).thenReturn(Optional.of(ticketType));
        when(ticketRepository.findByBookingItemId(601L)).thenReturn(List.of(ticket));
        when(paymentRepository.findByBookingIdAndStatus(501L, PaymentStatus.PAID))
                .thenReturn(List.of(paidPayment));

        bookingService.cancelBooking(501L, "buyer@example.com");

        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        assertEquals(TicketStatus.CANCELLED, ticket.getStatus());
        assertEquals(0, ticketType.getSoldQuantity());
        assertEquals(PaymentStatus.REFUND_PENDING, paidPayment.getStatus());
        verify(bookingRepository).findByIdForUpdate(501L);
        verify(bookingRepository, never()).findById(501L);
        verify(paymentRepository).saveAll(List.of(paidPayment));
    }
}
