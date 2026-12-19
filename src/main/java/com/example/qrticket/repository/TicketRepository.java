package com.example.qrticket.repository;

import com.example.qrticket.entity.Ticket;
import com.example.qrticket.entity.TicketStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;


import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    Optional<Ticket> findByTicketCode(String ticketCode);

    Optional<Ticket> findByQrToken(String qrToken);

    List<Ticket> findByBookingItemId(Long bookingItemId);

    List<Ticket> findByStatus(TicketStatus status);
    long countByStatus(TicketStatus status);

    @Query("""
            SELECT t
            FROM Ticket t
            JOIN FETCH t.bookingItem bi
            JOIN FETCH bi.booking b
            JOIN FETCH bi.ticketType tt
            JOIN FETCH tt.event e
            WHERE b.user.id = :userId
            ORDER BY t.createdAt DESC
            """)
    List<Ticket> findByUserId(@Param("userId") Long userId);

    @Query("""
            SELECT t
            FROM Ticket t
            JOIN FETCH t.bookingItem bi
            JOIN FETCH bi.booking b
            JOIN FETCH bi.ticketType tt
            JOIN FETCH tt.event e
            WHERE b.user.id = :userId
              AND t.status = :status
            ORDER BY t.createdAt DESC
            """)
    List<Ticket> findByUserIdAndStatus(
            @Param("userId") Long userId,
            @Param("status") TicketStatus status);

    @Query("""
            SELECT COUNT(t)
            FROM Ticket t
            WHERE t.bookingItem.ticketType.event.id = :eventId
              AND t.status = :status
            """)
    long countByEventIdAndStatus(
            @Param("eventId") Long eventId,
            @Param("status") TicketStatus status);

    @Query("""
            SELECT t
            FROM Ticket t
            JOIN FETCH t.bookingItem bi
            JOIN FETCH bi.booking b
            JOIN FETCH b.user u
            JOIN FETCH bi.ticketType tt
            WHERE tt.event.id = :eventId
            ORDER BY b.bookedAt DESC
            """)
    List<Ticket> findAttendeeTicketsByEventId(
            @Param("eventId") Long eventId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT t
            FROM Ticket t
            WHERE t.qrToken = :qrToken
            """)
    Optional<Ticket> findByQrTokenForUpdate(
            @Param("qrToken") String qrToken);

    @Query("""
            SELECT t
            FROM Ticket t
            JOIN FETCH t.bookingItem bi
            JOIN FETCH bi.booking b
            JOIN FETCH bi.ticketType tt
            WHERE tt.event.id = :eventId
              AND t.status = :status
            """)
    List<Ticket> findByEventIdAndStatus(
            @Param("eventId") Long eventId,
            @Param("status") TicketStatus status);

    boolean existsByBookingItemBookingIdAndStatus(
            Long bookingId,
            TicketStatus status);

}