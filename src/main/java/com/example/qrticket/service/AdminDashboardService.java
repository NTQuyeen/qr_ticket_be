package com.example.qrticket.service;

import com.example.qrticket.dto.admin.AdminDashboardResponse;
import com.example.qrticket.entity.BookingStatus;
import com.example.qrticket.entity.EventStatus;
import com.example.qrticket.entity.Role;
import com.example.qrticket.entity.TicketStatus;

import com.example.qrticket.repository.BookingRepository;
import com.example.qrticket.repository.CheckInRepository;
import com.example.qrticket.repository.EventCategoryRepository;
import com.example.qrticket.repository.EventRepository;
import com.example.qrticket.repository.TicketRepository;
import com.example.qrticket.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@Transactional(readOnly = true)
public class AdminDashboardService {

    private final UserRepository userRepository;
    private final EventCategoryRepository categoryRepository;
    private final EventRepository eventRepository;
    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final CheckInRepository checkInRepository;

    public AdminDashboardService(
            UserRepository userRepository,
            EventCategoryRepository categoryRepository,
            EventRepository eventRepository,
            BookingRepository bookingRepository,
            TicketRepository ticketRepository,
            CheckInRepository checkInRepository
    ) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.eventRepository = eventRepository;
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.checkInRepository = checkInRepository;
    }

    public AdminDashboardResponse getDashboard() {

        // Participant
        long totalParticipants =
                userRepository.countByRole(Role.PARTICIPANT);

        long activeParticipants =
                userRepository.countByRoleAndActiveTrue(Role.PARTICIPANT);

        // Organizer
        long totalOrganizers =
                userRepository.countByRole(Role.ORGANIZER);

        long activeOrganizers =
                userRepository.countByRoleAndActiveTrue(Role.ORGANIZER);

        // Category
        long totalCategories = categoryRepository.count();

        // Event
        long totalEvents = eventRepository.count();

        long publishedEvents =
                eventRepository.countByStatus(EventStatus.PUBLISHED);

        long cancelledEvents =
                eventRepository.countByStatus(EventStatus.CANCELLED);

        // Booking
        long confirmedBookings =
                bookingRepository.countByStatus(BookingStatus.CONFIRMED);

        // Ticket
        long validTickets =
                ticketRepository.countByStatus(TicketStatus.VALID);

        long usedTickets =
                ticketRepository.countByStatus(TicketStatus.USED);

        // Vé đã bán gồm vé còn hiệu lực và vé đã sử dụng
        long soldTickets = validTickets + usedTickets;

        // Số vé đã check-in
        long checkedInTickets = checkInRepository.count();

        // Tổng giá trị booking đã xác nhận
        BigDecimal confirmedBookingValue =
                bookingRepository.sumTotalAmountByStatus(
                        BookingStatus.CONFIRMED
                );

        if (confirmedBookingValue == null) {
            confirmedBookingValue = BigDecimal.ZERO;
        }

        return new AdminDashboardResponse(
                totalParticipants,
                activeParticipants,
                totalOrganizers,
                activeOrganizers,
                totalCategories,
                totalEvents,
                publishedEvents,
                cancelledEvents,
                confirmedBookings,
                soldTickets,
                checkedInTickets,
                confirmedBookingValue
        );
    }
}