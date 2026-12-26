
package com.example.qrticket.repository;

import com.example.qrticket.entity.TicketType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TicketTypeRepository
                extends JpaRepository<TicketType, Long> {

        List<TicketType> findByEventId(Long eventId);

        List<TicketType> findByEventIdAndName(
                        Long eventId,
                        String name);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("SELECT t FROM TicketType t WHERE t.id = :id")
        Optional<TicketType> findByIdForUpdate(
                        @Param("id") Long id);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("SELECT t FROM TicketType t WHERE t.event.id = :eventId ORDER BY t.id ASC")
        List<TicketType> findByEventIdOrderByIdAscForUpdate(
                        @Param("eventId") Long eventId);

        @Query("""
                        SELECT COALESCE(SUM(tt.quantity), 0)
                        FROM TicketType tt
                        WHERE tt.event.id = :eventId
                        """)
        long countTotalCapacityByEventId(
                        @Param("eventId") Long eventId);
}
