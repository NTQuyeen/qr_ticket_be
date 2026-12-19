package com.example.qrticket.service;

import com.example.qrticket.entity.EventStatus;
import com.example.qrticket.repository.EventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PublicEventServiceTest {

    @Mock
    private EventRepository eventRepository;

    private PublicEventService publicEventService;

    // Wednesday, 2026-12-16 14:30:00 Asia/Ho_Chi_Minh
    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final LocalDateTime FIXED_NOW = LocalDateTime.of(2026, 12, 16, 14, 30);

    @BeforeEach
    void setUp() {
        Instant fixedInstant = FIXED_NOW.atZone(ZONE).toInstant();
        publicEventService = new PublicEventService(eventRepository, Clock.fixed(fixedInstant, ZONE));
    }

    @Test
    void searchPublishedEvents_defaultsWhenParamsAreNull() {
        when(eventRepository.searchPublishedEvents(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of());

        publicEventService.searchPublishedEvents(null, null, null, null, null);

        verify(eventRepository).searchPublishedEvents(
                eq(EventStatus.PUBLISHED),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                isNull(),
                eq(Sort.by(Sort.Direction.ASC, "startTime")));
    }

    @Test
    void searchPublishedEvents_appliesTodayTimeFilterAndFreePriceType() {
        when(eventRepository.searchPublishedEvents(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of());

        publicEventService.searchPublishedEvents("  music ", 2L, "today", "free", "newest");

        verify(eventRepository).searchPublishedEvents(
                eq(EventStatus.PUBLISHED),
                eq("music"),
                eq(2L),
                eq(LocalDateTime.of(2026, 12, 16, 0, 0)),
                eq(LocalDateTime.of(2026, 12, 17, 0, 0)),
                eq("FREE"),
                eq(Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @Test
    void searchPublishedEvents_appliesThisWeekAndPaidAndStartTimeDesc() {
        when(eventRepository.searchPublishedEvents(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of());

        publicEventService.searchPublishedEvents(null, null, "THIS_WEEK", "PAID", "START_TIME_DESC");

        // 2026-12-16 is Wednesday -> next Monday is 2026-12-21 00:00
        verify(eventRepository).searchPublishedEvents(
                eq(EventStatus.PUBLISHED),
                isNull(),
                isNull(),
                eq(LocalDateTime.of(2026, 12, 16, 0, 0)),
                eq(LocalDateTime.of(2026, 12, 21, 0, 0)),
                eq("PAID"),
                eq(Sort.by(Sort.Direction.DESC, "startTime")));
    }

    @Test
    void searchPublishedEvents_appliesUpcomingTimeFilter() {
        when(eventRepository.searchPublishedEvents(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of());

        publicEventService.searchPublishedEvents(null, null, "UPCOMING", "ALL", "START_TIME_ASC");

        verify(eventRepository).searchPublishedEvents(
                eq(EventStatus.PUBLISHED),
                isNull(),
                isNull(),
                eq(FIXED_NOW),
                isNull(),
                isNull(),
                eq(Sort.by(Sort.Direction.ASC, "startTime")));
    }

    @Test
    void searchPublishedEvents_throwsOnInvalidTimeFilter() {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> publicEventService.searchPublishedEvents(null, null, "LAST_YEAR", null, null));

        assertTrue(ex.getMessage().contains("Invalid timeFilter"));
        verifyNoInteractions(eventRepository);
    }

    @Test
    void searchPublishedEvents_throwsOnInvalidPriceType() {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> publicEventService.searchPublishedEvents(null, null, null, "VIP", null));

        assertTrue(ex.getMessage().contains("Invalid priceType"));
        verifyNoInteractions(eventRepository);
    }

    @Test
    void searchPublishedEvents_throwsOnInvalidSortBy() {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> publicEventService.searchPublishedEvents(null, null, null, null, "RANDOM"));

        assertTrue(ex.getMessage().contains("Invalid sortBy"));
        verifyNoInteractions(eventRepository);
    }
}
