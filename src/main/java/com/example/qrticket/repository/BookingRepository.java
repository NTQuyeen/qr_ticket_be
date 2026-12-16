package com.example.qrticket.repository;

import com.example.qrticket.entity.Booking;
import com.example.qrticket.entity.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.math.BigDecimal;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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
}