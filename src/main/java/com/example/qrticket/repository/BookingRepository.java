package com.example.qrticket.repository;

import com.example.qrticket.entity.Booking;
import com.example.qrticket.entity.BookingStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    Optional<Booking> findByBookingCode(String bookingCode);

    List<Booking> findByUserId(Long userId);

    List<Booking> findByUserIdAndStatus(Long userId, BookingStatus status);

    long countByStatus(BookingStatus status);

    @Query("""
            SELECT SUM(b.totalAmount)
            FROM Booking b
            WHERE b.status = :status
            """)
    BigDecimal sumTotalAmountByStatus(
            @Param("status") BookingStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Booking b WHERE b.id = :id")
    Optional<Booking> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT b.id
            FROM Booking b
            WHERE b.status = :status
              AND b.expiresAt IS NOT NULL
              AND b.expiresAt <= :now
            """)
    List<Long> findExpiredPendingBookingIds(
            @Param("status") BookingStatus status,
            @Param("now") LocalDateTime now);

    @Query("""
            SELECT DISTINCT b
            FROM Booking b
            JOIN BookingItem bi ON bi.booking = b
            WHERE bi.ticketType.event.id = :eventId
              AND b.status = :status
            """)
    List<Booking> findPendingBookingsByEventId(
            @Param("eventId") Long eventId,
            @Param("status") BookingStatus status);
}
