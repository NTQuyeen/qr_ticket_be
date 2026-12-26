package com.example.qrticket.repository;

import com.example.qrticket.entity.Event;
import com.example.qrticket.entity.EventStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Event e WHERE e.id = :id")
    Optional<Event> findByIdForUpdate(@Param("id") Long id);

    List<Event> findByStatus(EventStatus status);

    List<Event> findByOrganizerId(Long organizerId);

    List<Event> findByCategoryId(Long categoryId);

    Optional<Event> findByIdAndOrganizerId(
            Long id,
            Long organizerId);

    long countByStatus(EventStatus status);

    List<Event> findAllByOrderByCreatedAtDesc();

    @Query("""
            SELECT e FROM Event e
            LEFT JOIN e.category c
            WHERE e.status = :status
              AND (:categoryId IS NULL OR c.id = :categoryId)
              AND (
                  :keyword IS NULL OR :keyword = ''
                  OR LOWER(e.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
                  OR LOWER(e.location) LIKE LOWER(CONCAT('%', :keyword, '%'))
              )
              AND (:fromTime IS NULL OR e.startTime >= :fromTime)
              AND (:toTime IS NULL OR e.startTime < :toTime)
              AND (
                  :priceType IS NULL
                  OR (:priceType = 'FREE' AND EXISTS (
                      SELECT t.id FROM TicketType t WHERE t.event = e AND t.price = 0
                  ))
                  OR (:priceType = 'PAID' AND EXISTS (
                      SELECT t.id FROM TicketType t WHERE t.event = e AND t.price > 0
                  ))
              )
            """)
    List<Event> searchPublishedEvents(
            @Param("status") EventStatus status,
            @Param("keyword") String keyword,
            @Param("categoryId") Long categoryId,
            @Param("fromTime") LocalDateTime fromTime,
            @Param("toTime") LocalDateTime toTime,
            @Param("priceType") String priceType,
            Sort sort);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Event e
            SET e.status = :completedStatus,
                e.updatedAt = :now
            WHERE e.status = :publishedStatus
              AND e.endTime <= :now
            """)
    int markExpiredPublishedEventsAsCompleted(
            @Param("publishedStatus") EventStatus publishedStatus,
            @Param("completedStatus") EventStatus completedStatus,
            @Param("now") LocalDateTime now);
}