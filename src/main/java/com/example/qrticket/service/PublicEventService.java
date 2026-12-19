package com.example.qrticket.service;

import com.example.qrticket.dto.event.EventResponse;
import com.example.qrticket.entity.EventStatus;
import com.example.qrticket.repository.EventRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Locale;

@Service
public class PublicEventService {

    private final EventRepository eventRepository;
    private final Clock clock;

    @Autowired
    public PublicEventService(EventRepository eventRepository) {
        this(eventRepository, Clock.systemDefaultZone());
    }

    PublicEventService(EventRepository eventRepository, Clock clock) {
        this.eventRepository = eventRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<EventResponse> searchPublishedEvents(
            String keyword,
            Long categoryId,
            String timeFilter,
            String priceType,
            String sortBy) {
        String normalizedKeyword = (keyword == null || keyword.isBlank())
                ? null
                : keyword.trim();

        TimeRange timeRange = resolveTimeRange(timeFilter);
        String normalizedPriceType = resolvePriceType(priceType);
        Sort sort = resolveSort(sortBy);

        return eventRepository.searchPublishedEvents(
                EventStatus.PUBLISHED,
                normalizedKeyword,
                categoryId,
                timeRange.from(),
                timeRange.to(),
                normalizedPriceType,
                sort)
                .stream()
                .map(EventResponse::fromEntity)
                .toList();
    }

    private TimeRange resolveTimeRange(String timeFilter) {
        if (timeFilter == null || timeFilter.isBlank()) {
            return new TimeRange(null, null);
        }

        String normalized = timeFilter.trim().toUpperCase(Locale.ROOT);
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();

        return switch (normalized) {
            case "ALL" -> new TimeRange(null, null);
            case "TODAY" -> new TimeRange(
                    today.atStartOfDay(),
                    today.plusDays(1).atStartOfDay());
            case "THIS_WEEK" -> new TimeRange(
                    today.atStartOfDay(),
                    today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atStartOfDay());
            case "UPCOMING" -> new TimeRange(now, null);
            default -> throw new IllegalArgumentException(
                    "Invalid timeFilter. Supported values: ALL, TODAY, THIS_WEEK, UPCOMING");
        };
    }

    private String resolvePriceType(String priceType) {
        if (priceType == null || priceType.isBlank()) {
            return null;
        }

        String normalized = priceType.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "ALL" -> null;
            case "FREE" -> "FREE";
            case "PAID" -> "PAID";
            default -> throw new IllegalArgumentException(
                    "Invalid priceType. Supported values: ALL, FREE, PAID");
        };
    }

    private Sort resolveSort(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            return Sort.by(Sort.Direction.ASC, "startTime");
        }

        String normalized = sortBy.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "START_TIME_ASC" -> Sort.by(Sort.Direction.ASC, "startTime");
            case "START_TIME_DESC" -> Sort.by(Sort.Direction.DESC, "startTime");
            case "NEWEST" -> Sort.by(Sort.Direction.DESC, "createdAt");
            default -> throw new IllegalArgumentException(
                    "Invalid sortBy. Supported values: START_TIME_ASC, START_TIME_DESC, NEWEST");
        };
    }

    private record TimeRange(LocalDateTime from, LocalDateTime to) {
    }
}
