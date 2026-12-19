package com.example.qrticket.service;

import com.example.qrticket.dto.booking.TicketResponse;
import com.example.qrticket.entity.Ticket;
import com.example.qrticket.entity.TicketStatus;
import com.example.qrticket.entity.User;
import com.example.qrticket.repository.TicketRepository;
import com.example.qrticket.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

@Service
public class TicketService {

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;

    public TicketService(
            TicketRepository ticketRepository,
            UserRepository userRepository) {
        this.ticketRepository = ticketRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<TicketResponse> findMyTickets(String email) {
        return findMyTickets(email, null);
    }

    @Transactional(readOnly = true)
    public List<TicketResponse> findMyTickets(String email, String status) {
        User user = getActiveUser(email);

        List<Ticket> tickets;
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status.trim())) {
            tickets = ticketRepository.findByUserId(user.getId());
        } else {
            TicketStatus ticketStatus = parseStatus(status);
            tickets = ticketRepository.findByUserIdAndStatus(user.getId(), ticketStatus);
        }

        return tickets.stream()
                .map(TicketResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public TicketResponse findMyTicket(Long ticketId, String email) {
        User user = getActiveUser(email);

        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Ticket not found with id: " + ticketId));

        Long ticketUserId = ticket.getBookingItem()
                .getBooking()
                .getUser()
                .getId();

        if (!ticketUserId.equals(user.getId())) {
            throw new AccessDeniedException(
                    "You do not have permission to view this ticket");
        }

        return TicketResponse.fromEntity(ticket);
    }

    private User getActiveUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (!user.isActive()) {
            throw new AccessDeniedException("Your account is inactive");
        }

        return user;
    }

    private TicketStatus parseStatus(String status) {
        try {
            return TicketStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(
                    "Invalid ticket status. Supported values: ALL, VALID, USED, CANCELLED");
        }
    }
}
