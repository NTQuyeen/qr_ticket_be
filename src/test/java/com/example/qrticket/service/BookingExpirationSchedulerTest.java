package com.example.qrticket.service;

import com.example.qrticket.entity.BookingStatus;
import com.example.qrticket.repository.BookingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingExpirationSchedulerTest {

    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private PaymentService paymentService;

    private BookingExpirationScheduler scheduler;

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final LocalDateTime FIXED_NOW = LocalDateTime.of(2026, 12, 20, 22, 15, 0);

    @BeforeEach
    void setUp() {
        Instant instant = FIXED_NOW.atZone(ZONE).toInstant();
        scheduler = new BookingExpirationScheduler(bookingRepository, paymentService, Clock.fixed(instant, ZONE));
    }

    @Test
    void expireOverdueBookings_expiresAllOverduePendingBookings() {
        when(bookingRepository.findExpiredPendingBookingIds(BookingStatus.PENDING, FIXED_NOW))
                .thenReturn(List.of(10L, 11L));
        when(paymentService.expirePendingBookingById(10L)).thenReturn(true);
        when(paymentService.expirePendingBookingById(11L)).thenReturn(true);

        int count = scheduler.expireOverdueBookings();

        assertEquals(2, count);
        verify(paymentService).expirePendingBookingById(10L);
        verify(paymentService).expirePendingBookingById(11L);
    }

    @Test
    void expireOverdueBookings_continuesWhenOneBookingFails() {
        when(bookingRepository.findExpiredPendingBookingIds(BookingStatus.PENDING, FIXED_NOW))
                .thenReturn(List.of(10L, 11L));
        when(paymentService.expirePendingBookingById(10L)).thenThrow(new RuntimeException("DB lock timeout"));
        when(paymentService.expirePendingBookingById(11L)).thenReturn(true);

        int count = scheduler.expireOverdueBookings();

        assertEquals(1, count);
        verify(paymentService).expirePendingBookingById(11L);
    }
}
