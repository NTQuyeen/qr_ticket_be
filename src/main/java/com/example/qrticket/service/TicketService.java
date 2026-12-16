package com.example.qrticket.service;

import com.example.qrticket.dto.booking.TicketResponse;
import com.example.qrticket.entity.Ticket;
import com.example.qrticket.entity.User;
import com.example.qrticket.repository.BookingItemRepository;
import com.example.qrticket.repository.TicketRepository;
import com.example.qrticket.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class TicketService {

    private final TicketRepository ticketRepository;
    private final BookingItemRepository bookingItemRepository;
    private final UserRepository userRepository;

    public TicketService(
            TicketRepository ticketRepository,
            BookingItemRepository bookingItemRepository,
            UserRepository userRepository
    ) {
        this.ticketRepository = ticketRepository;
        this.bookingItemRepository = bookingItemRepository;
        this.userRepository = userRepository;
    }

    public List<TicketResponse> findMyTickets(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        return ticketRepository.findByUserId(user.getId())
                .stream()
                .map(TicketResponse::fromEntity)
                .toList();
    }

    public TicketResponse findMyTicket(Long ticketId, String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Ticket not found with id: " + ticketId
                        )
                );

        Long ticketUserId = ticket.getBookingItem()
                .getBooking()
                .getUser()
                .getId();

        if (!ticketUserId.equals(user.getId())) {
            throw new AccessDeniedException(
                    "You do not have permission to view this ticket"
            );
        }

        return TicketResponse.fromEntity(ticket);
    }
}