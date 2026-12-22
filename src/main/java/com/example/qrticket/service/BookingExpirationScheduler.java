package com.example.qrticket.service;

import com.example.qrticket.entity.BookingStatus;
import com.example.qrticket.repository.BookingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Component
public class BookingExpirationScheduler {

    private static final Logger log = LoggerFactory.getLogger(BookingExpirationScheduler.class);

    private final BookingRepository bookingRepository;
    private final PaymentService paymentService;
    private final Clock clock;

    @Autowired
    public BookingExpirationScheduler(
            BookingRepository bookingRepository,
            PaymentService paymentService) {
        this(bookingRepository, paymentService, Clock.systemDefaultZone());
    }

    BookingExpirationScheduler(
            BookingRepository bookingRepository,
            PaymentService paymentService,
            Clock clock) {
        this.bookingRepository = bookingRepository;
        this.paymentService = paymentService;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.scheduler.booking-expiration-delay-ms:30000}")
    public int expireOverdueBookings() {
        LocalDateTime now = LocalDateTime.now(clock);
        List<Long> expiredIds = bookingRepository.findExpiredPendingBookingIds(
                BookingStatus.PENDING,
                now);

        int expiredCount = 0;
        for (Long bookingId : expiredIds) {
            try {
                if (paymentService.expirePendingBookingById(bookingId)) {
                    expiredCount++;
                }
            } catch (Exception ex) {
                log.warn("Failed to expire pending booking {}: {}", bookingId, ex.getMessage());
            }
        }

        if (expiredCount > 0) {
            log.info("Expired {} overdue PENDING booking(s) at {}", expiredCount, now);
        }

        return expiredCount;
    }
}
