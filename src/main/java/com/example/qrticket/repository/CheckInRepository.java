package com.example.qrticket.repository;

import com.example.qrticket.entity.CheckIn;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CheckInRepository extends JpaRepository<CheckIn, Long> {

    Optional<CheckIn> findByTicketId(Long ticketId);

    boolean existsByTicketId(Long ticketId);

    List<CheckIn> findByCheckedInById(Long userId);

    List<CheckIn> findByTicket_BookingItem_TicketType_Event_IdOrderByCheckedInAtDesc(
            Long eventId);
}