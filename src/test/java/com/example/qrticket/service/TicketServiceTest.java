package com.example.qrticket.service;

import com.example.qrticket.dto.booking.TicketResponse;
import com.example.qrticket.entity.*;
import com.example.qrticket.repository.TicketRepository;
import com.example.qrticket.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

    @Mock
    private TicketRepository ticketRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TicketService ticketService;

    private User participant;
    private Ticket sampleTicket;

    @BeforeEach
    void setUp() {
        participant = new User();
        participant.setId(10L);
        participant.setName("Participant A");
        participant.setEmail("participant@example.com");
        participant.setRole(Role.PARTICIPANT);
        participant.setActive(true);

        Event event = new Event();
        event.setId(100L);
        event.setTitle("Live Concert 2026");
        event.setLocation("Hanoi Opera House");
        event.setStartTime(LocalDateTime.of(2026, 12, 25, 19, 0));
        event.setEndTime(LocalDateTime.of(2026, 12, 25, 22, 0));
        event.setImageUrl("/uploads/events/concert.jpg");

        TicketType ticketType = new TicketType();
        ticketType.setId(20L);
        ticketType.setName("VIP");
        ticketType.setEvent(event);

        Booking booking = new Booking();
        booking.setId(30L);
        booking.setBookingCode("BK-2026-0001");
        booking.setUser(participant);

        BookingItem bookingItem = new BookingItem();
        bookingItem.setId(40L);
        bookingItem.setBooking(booking);
        bookingItem.setTicketType(ticketType);

        sampleTicket = new Ticket();
        sampleTicket.setId(50L);
        sampleTicket.setTicketCode("TK-2026-0001");
        sampleTicket.setQrToken("qr-secret-token");
        sampleTicket.setStatus(TicketStatus.VALID);
        sampleTicket.setCreatedAt(LocalDateTime.of(2026, 12, 17, 20, 0));
        sampleTicket.setBookingItem(bookingItem);
    }

    @Test
    void findMyTickets_returnsTicketsWithEventAndBookingDetails() {
        when(userRepository.findByEmail("participant@example.com")).thenReturn(Optional.of(participant));
        when(ticketRepository.findByUserId(10L)).thenReturn(List.of(sampleTicket));

        List<TicketResponse> result = ticketService.findMyTickets("participant@example.com", null);

        assertEquals(1, result.size());
        TicketResponse item = result.get(0);
        assertEquals(50L, item.getId());
        assertEquals("TK-2026-0001", item.getTicketCode());
        assertEquals("VALID", item.getStatus());
        assertEquals(30L, item.getBookingId());
        assertEquals("BK-2026-0001", item.getBookingCode());
        assertEquals("VIP", item.getTicketTypeName());
        assertEquals(100L, item.getEventId());
        assertEquals("Live Concert 2026", item.getEventTitle());
        assertEquals("Hanoi Opera House", item.getEventLocation());
        assertEquals("/uploads/events/concert.jpg", item.getEventImageUrl());
    }

    @Test
    void findMyTickets_filtersByValidStatus() {
        when(userRepository.findByEmail("participant@example.com")).thenReturn(Optional.of(participant));
        when(ticketRepository.findByUserIdAndStatus(10L, TicketStatus.USED)).thenReturn(List.of());

        List<TicketResponse> result = ticketService.findMyTickets("participant@example.com", "used");

        assertTrue(result.isEmpty());
        verify(ticketRepository).findByUserIdAndStatus(10L, TicketStatus.USED);
    }

    @Test
    void findMyTickets_throwsOnInvalidStatus() {
        when(userRepository.findByEmail("participant@example.com")).thenReturn(Optional.of(participant));

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> ticketService.findMyTickets("participant@example.com", "EXPIRED"));

        assertTrue(ex.getMessage().contains("Invalid ticket status"));
        verifyNoInteractions(ticketRepository);
    }

    @Test
    void findMyTickets_throwsAccessDeniedWhenUserInactive() {
        participant.setActive(false);
        when(userRepository.findByEmail("participant@example.com")).thenReturn(Optional.of(participant));

        assertThrows(
                AccessDeniedException.class,
                () -> ticketService.findMyTickets("participant@example.com", null));
    }

    @Test
    void findMyTicket_throwsAccessDeniedForOtherUserTicket() {
        User otherUser = new User();
        otherUser.setId(99L);
        otherUser.setEmail("other@example.com");
        otherUser.setActive(true);

        when(userRepository.findByEmail("other@example.com")).thenReturn(Optional.of(otherUser));
        when(ticketRepository.findById(50L)).thenReturn(Optional.of(sampleTicket));

        assertThrows(
                AccessDeniedException.class,
                () -> ticketService.findMyTicket(50L, "other@example.com"));
    }
}
