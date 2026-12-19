package com.example.qrticket.service;

import com.example.qrticket.entity.EventStatus;
import com.example.qrticket.repository.EventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventStatusSchedulerTest {

    @Mock
    private EventRepository eventRepository;

    private EventStatusScheduler scheduler;

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final LocalDateTime FIXED_NOW = LocalDateTime.of(2026, 12, 17, 21, 45);

    @BeforeEach
    void setUp() {
        Instant fixedInstant = FIXED_NOW.atZone(ZONE).toInstant();
        scheduler = new EventStatusScheduler(eventRepository, Clock.fixed(fixedInstant, ZONE));
    }

    @Test
    void completeExpiredEvents_marksPublishedEventsEndedBeforeNowAsCompleted() {
        when(eventRepository.markExpiredPublishedEventsAsCompleted(
                EventStatus.PUBLISHED,
                EventStatus.COMPLETED,
                FIXED_NOW))
                .thenReturn(3);

        int updated = scheduler.completeExpiredEvents();

        assertEquals(3, updated);
        verify(eventRepository).markExpiredPublishedEventsAsCompleted(
                EventStatus.PUBLISHED,
                EventStatus.COMPLETED,
                FIXED_NOW);
    }

    @Test
    void completeExpiredEvents_returnsZeroWhenNoExpiredEvents() {
        when(eventRepository.markExpiredPublishedEventsAsCompleted(
                EventStatus.PUBLISHED,
                EventStatus.COMPLETED,
                FIXED_NOW))
                .thenReturn(0);

        int updated = scheduler.completeExpiredEvents();

        assertEquals(0, updated);
        verify(eventRepository).markExpiredPublishedEventsAsCompleted(
                EventStatus.PUBLISHED,
                EventStatus.COMPLETED,
                FIXED_NOW);
    }
}
