package com.example.qrticket.service;

import com.example.qrticket.entity.EventStatus;
import com.example.qrticket.repository.EventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Component
public class EventStatusScheduler {

    private static final Logger log = LoggerFactory.getLogger(EventStatusScheduler.class);

    private final EventRepository eventRepository;
    private final Clock clock;

    @Autowired
    public EventStatusScheduler(EventRepository eventRepository) {
        this(eventRepository, Clock.systemDefaultZone());
    }

    EventStatusScheduler(EventRepository eventRepository, Clock clock) {
        this.eventRepository = eventRepository;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.scheduler.event-completion-delay-ms:60000}")
    @Transactional
    public int completeExpiredEvents() {
        LocalDateTime now = LocalDateTime.now(clock);
        int updatedCount = eventRepository.markExpiredPublishedEventsAsCompleted(
                EventStatus.PUBLISHED,
                EventStatus.COMPLETED,
                now);

        if (updatedCount > 0) {
            log.info("Marked {} expired published event(s) as COMPLETED at {}", updatedCount, now);
        }

        return updatedCount;
    }
}
