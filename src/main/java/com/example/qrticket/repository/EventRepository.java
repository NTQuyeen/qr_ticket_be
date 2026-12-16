package com.example.qrticket.repository;

import com.example.qrticket.entity.Event;
import com.example.qrticket.entity.EventStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventRepository extends JpaRepository<Event, Long> {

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
            ORDER BY e.startTime ASC
            """)
    List<Event> searchPublishedEvents(
            @Param("status") EventStatus status,
            @Param("keyword") String keyword,
            @Param("categoryId") Long categoryId);
}