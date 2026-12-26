package com.example.qrticket.service;

import com.example.qrticket.dto.booking.BookingResponse;
import com.example.qrticket.dto.payment.VnpayCreateUrlResponse;
import com.example.qrticket.dto.payment.VnpayVerifyResponse;
import com.example.qrticket.entity.*;
import com.example.qrticket.repository.BookingRepository;
import com.example.qrticket.repository.PaymentRepository;
import com.example.qrticket.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private BookingService bookingService;
    @Mock
    private VnpayService vnpayService;

    private PaymentService paymentService;

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final LocalDateTime FIXED_NOW = LocalDateTime.of(2026, 12, 20, 22, 0, 0);

    private User participant;
    private Booking pendingBooking;

    @BeforeEach
    void setUp() {
        Instant instant = FIXED_NOW.atZone(ZONE).toInstant();
        paymentService = new PaymentService(
                bookingRepository,
                paymentRepository,
                userRepository,
                bookingService,
                vnpayService,
                Clock.fixed(instant, ZONE));

        participant = new User();
        participant.setId(1L);
        participant.setEmail("buyer@example.com");
        participant.setRole(Role.PARTICIPANT);
        participant.setActive(true);

        pendingBooking = new Booking();
        pendingBooking.setId(45L);
        pendingBooking.setBookingCode("BK-TEST45");
        pendingBooking.setUser(participant);
        pendingBooking.setTotalAmount(new BigDecimal("500000"));
        pendingBooking.setStatus(BookingStatus.PENDING);
        pendingBooking.setBookedAt(FIXED_NOW.minusMinutes(2));
        pendingBooking.setExpiresAt(FIXED_NOW.plusMinutes(8));
    }

    @Test
    void createVnpayUrl_createsPendingPaymentAndSupersedesOlderPendingPayments() {
        Payment oldPending = new Payment();
        oldPending.setId(88L);
        oldPending.setBooking(pendingBooking);
        oldPending.setStatus(PaymentStatus.PENDING);

        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(participant));
        when(bookingRepository.findByIdForUpdate(45L)).thenReturn(Optional.of(pendingBooking));
        when(paymentRepository.findByBookingIdAndStatus(45L, PaymentStatus.PENDING))
                .thenReturn(List.of(oldPending));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            if (p.getId() == null) p.setId(99L);
            return p;
        });
        when(vnpayService.createPaymentUrl(any(), eq(new BigDecimal("500000")), any(), eq("127.0.0.1"), eq(FIXED_NOW), eq(pendingBooking.getExpiresAt())))
                .thenReturn("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?vnp_SecureHash=abc");
        when(vnpayService.getReturnUrl()).thenReturn("http://10.0.2.2:8080/api/payments/vnpay/return");

        VnpayCreateUrlResponse response = paymentService.createVnpayUrl("buyer@example.com", 45L, "127.0.0.1");

        assertEquals(99L, response.getPaymentId());
        assertEquals(45L, response.getBookingId());
        assertEquals(PaymentStatus.CANCELLED, oldPending.getStatus());
        assertTrue(response.getPaymentUrl().contains("sandbox.vnpayment.vn"));
        assertEquals("http://10.0.2.2:8080/api/payments/vnpay/return", response.getReturnUrl());
        verify(paymentRepository).saveAll(List.of(oldPending));
        verify(paymentRepository).save(any(Payment.class));
    }

    @Test
    void createVnpayUrl_whenGatewayUrlFails_doesNotPersistOrphanPayment() {
        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(participant));
        when(bookingRepository.findByIdForUpdate(45L)).thenReturn(Optional.of(pendingBooking));
        when(vnpayService.createPaymentUrl(any(), any(), any(), any(), any(), any()))
                .thenThrow(new IllegalStateException("VNPay not configured"));

        assertThrows(
                IllegalStateException.class,
                () -> paymentService.createVnpayUrl("buyer@example.com", 45L, "127.0.0.1"));

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void createVnpayUrl_expiredBooking_expiresAndThrowsConflict() {
        pendingBooking.setExpiresAt(FIXED_NOW.minusMinutes(1));
        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(participant));
        when(bookingRepository.findByIdForUpdate(45L)).thenReturn(Optional.of(pendingBooking));
        when(paymentRepository.findByBookingIdAndStatus(45L, PaymentStatus.PENDING)).thenReturn(List.of());

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> paymentService.createVnpayUrl("buyer@example.com", 45L, "127.0.0.1"));

        assertTrue(ex.getMessage().contains("expired"));
        assertEquals(BookingStatus.CANCELLED, pendingBooking.getStatus());
        verify(bookingService).releaseBookingInventory(pendingBooking, FIXED_NOW);
    }

    @Test
    void verifyVnpayReturn_validSuccessCode00_locksBookingThenPaymentAndConfirms() {
        Payment payment = new Payment();
        payment.setId(99L);
        payment.setBooking(pendingBooking);
        payment.setAmount(new BigDecimal("500000"));
        payment.setStatus(PaymentStatus.PENDING);
        payment.setTransactionCode("VNP45TXN1");

        Map<String, String> params = new HashMap<>();
        params.put("vnp_TxnRef", "VNP45TXN1");
        params.put("vnp_Amount", "50000000");
        params.put("vnp_ResponseCode", "00");
        params.put("vnp_TransactionStatus", "00");
        params.put("vnp_TransactionNo", "14555666");
        params.put("vnp_SecureHash", "validhash");

        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(participant));
        when(vnpayService.verifySignature(params)).thenReturn(true);
        when(vnpayService.matchesTmnCode(null)).thenReturn(true);
        when(paymentRepository.findBookingIdByTransactionCode("VNP45TXN1")).thenReturn(Optional.of(45L));
        when(bookingRepository.findByIdForUpdate(45L)).thenReturn(Optional.of(pendingBooking));
        when(paymentRepository.findByTransactionCodeForUpdate("VNP45TXN1")).thenReturn(Optional.of(payment));
        when(paymentRepository.findByBookingIdAndStatus(45L, PaymentStatus.PENDING)).thenReturn(List.of());
        when(vnpayService.describeResponseCode("00")).thenReturn("Thanh toán VNPay thành công.");
        when(bookingService.buildResponse(pendingBooking)).thenReturn(new BookingResponse(pendingBooking, List.of()));

        VnpayVerifyResponse response = paymentService.verifyVnpayReturn("buyer@example.com", params);

        assertTrue(response.isSuccess());
        assertEquals("00", response.getResponseCode());
        assertEquals(PaymentStatus.PAID, payment.getStatus());
        assertEquals("14555666", payment.getGatewayTransactionNo());
        assertEquals(BookingStatus.CONFIRMED, pendingBooking.getStatus());
        assertNull(pendingBooking.getExpiresAt());
        verify(bookingService).generateTicketsForBooking(pendingBooking, FIXED_NOW);
    }

    @Test
    void verifyVnpayReturn_duplicateSuccessCallback_isIdempotentWithoutExtraTickets() {
        pendingBooking.setStatus(BookingStatus.CONFIRMED);
        pendingBooking.setExpiresAt(null);

        Payment payment = new Payment();
        payment.setId(99L);
        payment.setBooking(pendingBooking);
        payment.setAmount(new BigDecimal("500000"));
        payment.setStatus(PaymentStatus.PAID);
        payment.setTransactionCode("VNP45TXN1");

        Map<String, String> params = Map.of(
                "vnp_TxnRef", "VNP45TXN1",
                "vnp_Amount", "50000000",
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_SecureHash", "validhash");

        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(participant));
        when(vnpayService.verifySignature(params)).thenReturn(true);
        when(vnpayService.matchesTmnCode(null)).thenReturn(true);
        when(paymentRepository.findBookingIdByTransactionCode("VNP45TXN1")).thenReturn(Optional.of(45L));
        when(bookingRepository.findByIdForUpdate(45L)).thenReturn(Optional.of(pendingBooking));
        when(paymentRepository.findByTransactionCodeForUpdate("VNP45TXN1")).thenReturn(Optional.of(payment));
        when(vnpayService.describeResponseCode("00")).thenReturn("Thanh toán VNPay thành công.");
        when(bookingService.buildResponse(pendingBooking)).thenReturn(new BookingResponse(pendingBooking, List.of()));

        VnpayVerifyResponse response = paymentService.verifyVnpayReturn("buyer@example.com", params);

        assertTrue(response.isSuccess());
        verify(bookingService, never()).generateTicketsForBooking(any(), any());
    }

    @Test
    void verifyVnpayReturn_lateSuccessAfterBookingExpired_marksRefundPendingAndPreservesGatewayProof() {
        pendingBooking.setStatus(BookingStatus.CANCELLED);

        Payment payment = new Payment();
        payment.setId(99L);
        payment.setBooking(pendingBooking);
        payment.setAmount(new BigDecimal("500000"));
        payment.setStatus(PaymentStatus.EXPIRED);
        payment.setTransactionCode("VNP45TXN1");

        Map<String, String> params = Map.of(
                "vnp_TxnRef", "VNP45TXN1",
                "vnp_Amount", "50000000",
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_TransactionNo", "14999888",
                "vnp_SecureHash", "validhash");

        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(participant));
        when(vnpayService.verifySignature(params)).thenReturn(true);
        when(vnpayService.matchesTmnCode(null)).thenReturn(true);
        when(paymentRepository.findBookingIdByTransactionCode("VNP45TXN1")).thenReturn(Optional.of(45L));
        when(bookingRepository.findByIdForUpdate(45L)).thenReturn(Optional.of(pendingBooking));
        when(paymentRepository.findByTransactionCodeForUpdate("VNP45TXN1")).thenReturn(Optional.of(payment));
        when(vnpayService.describeResponseCode("00")).thenReturn("Thanh toán VNPay thành công.");
        when(bookingService.buildResponse(pendingBooking)).thenReturn(new BookingResponse(pendingBooking, List.of()));

        VnpayVerifyResponse response = paymentService.verifyVnpayReturn("buyer@example.com", params);

        assertFalse(response.isSuccess());
        assertEquals(PaymentStatus.REFUND_PENDING, payment.getStatus());
        assertEquals("14999888", payment.getGatewayTransactionNo());
        assertEquals("00", payment.getGatewayResponseCode());
        verify(paymentRepository).save(payment);
        verify(bookingService, never()).generateTicketsForBooking(any(), any());
    }

    @Test
    void processVnpayIpn_validatesSignatureAmountAndConfirmsIdempotently() {
        Map<String, String> badSigParams = Map.of("vnp_TxnRef", "VNP45TXN1");
        when(vnpayService.verifySignature(badSigParams)).thenReturn(false);
        assertEquals("97", paymentService.processVnpayIpn(badSigParams).get("RspCode"));

        Payment payment = new Payment();
        payment.setId(99L);
        payment.setBooking(pendingBooking);
        payment.setAmount(new BigDecimal("500000"));
        payment.setStatus(PaymentStatus.PENDING);
        payment.setTransactionCode("VNP45TXN1");

        Map<String, String> okParams = Map.of(
                "vnp_TxnRef", "VNP45TXN1",
                "vnp_Amount", "50000000",
                "vnp_ResponseCode", "00",
                "vnp_TransactionStatus", "00",
                "vnp_TransactionNo", "14555666",
                "vnp_SecureHash", "validhash");

        when(vnpayService.verifySignature(okParams)).thenReturn(true);
        when(vnpayService.matchesTmnCode(null)).thenReturn(true);
        when(paymentRepository.findBookingIdByTransactionCode("VNP45TXN1")).thenReturn(Optional.of(45L));
        when(bookingRepository.findByIdForUpdate(45L)).thenReturn(Optional.of(pendingBooking));
        when(paymentRepository.findByTransactionCodeForUpdate("VNP45TXN1")).thenReturn(Optional.of(payment));
        when(paymentRepository.findByBookingIdAndStatus(45L, PaymentStatus.PENDING)).thenReturn(List.of());
        when(vnpayService.describeResponseCode("00")).thenReturn("Thanh toán VNPay thành công.");

        Map<String, String> firstIpn = paymentService.processVnpayIpn(okParams);
        assertEquals("00", firstIpn.get("RspCode"));
        assertEquals(PaymentStatus.PAID, payment.getStatus());

        Map<String, String> secondIpn = paymentService.processVnpayIpn(okParams);
        assertEquals("02", secondIpn.get("RspCode"));
    }

    @Test
    void verifyVnpayReturn_invalidSignature_throwsIllegalArgumentException() {
        Map<String, String> params = Map.of("vnp_TxnRef", "VNP45TXN1", "vnp_SecureHash", "bad");
        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(participant));
        when(vnpayService.verifySignature(params)).thenReturn(false);

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> paymentService.verifyVnpayReturn("buyer@example.com", params));

        assertTrue(ex.getMessage().contains("signature"));
    }

    @Test
    void verifyVnpayReturn_amountMismatch_throwsIllegalArgumentException() {
        Payment payment = new Payment();
        payment.setId(99L);
        payment.setBooking(pendingBooking);
        payment.setAmount(new BigDecimal("500000"));
        payment.setStatus(PaymentStatus.PENDING);
        payment.setTransactionCode("VNP45TXN1");

        Map<String, String> params = Map.of(
                "vnp_TxnRef", "VNP45TXN1",
                "vnp_Amount", "100",
                "vnp_ResponseCode", "00",
                "vnp_SecureHash", "validhash");

        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(participant));
        when(vnpayService.verifySignature(params)).thenReturn(true);
        when(vnpayService.matchesTmnCode(null)).thenReturn(true);
        when(paymentRepository.findBookingIdByTransactionCode("VNP45TXN1")).thenReturn(Optional.of(45L));
        when(bookingRepository.findByIdForUpdate(45L)).thenReturn(Optional.of(pendingBooking));
        when(paymentRepository.findByTransactionCodeForUpdate("VNP45TXN1")).thenReturn(Optional.of(payment));

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> paymentService.verifyVnpayReturn("buyer@example.com", params));

        assertTrue(ex.getMessage().contains("amount"));
    }

    @Test
    void verifyVnpayReturn_cancelledByUserCode24_marksPaymentFailedAndKeepsBookingPending() {
        Payment payment = new Payment();
        payment.setId(99L);
        payment.setBooking(pendingBooking);
        payment.setAmount(new BigDecimal("500000"));
        payment.setStatus(PaymentStatus.PENDING);
        payment.setTransactionCode("VNP45TXN1");

        Map<String, String> params = Map.of(
                "vnp_TxnRef", "VNP45TXN1",
                "vnp_Amount", "50000000",
                "vnp_ResponseCode", "24",
                "vnp_SecureHash", "validhash");

        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(participant));
        when(vnpayService.verifySignature(params)).thenReturn(true);
        when(vnpayService.matchesTmnCode(null)).thenReturn(true);
        when(paymentRepository.findBookingIdByTransactionCode("VNP45TXN1")).thenReturn(Optional.of(45L));
        when(bookingRepository.findByIdForUpdate(45L)).thenReturn(Optional.of(pendingBooking));
        when(paymentRepository.findByTransactionCodeForUpdate("VNP45TXN1")).thenReturn(Optional.of(payment));
        when(vnpayService.describeResponseCode("24")).thenReturn("Khách hàng đã hủy giao dịch thanh toán.");
        when(bookingService.buildResponse(pendingBooking)).thenReturn(new BookingResponse(pendingBooking, List.of()));

        VnpayVerifyResponse response = paymentService.verifyVnpayReturn("buyer@example.com", params);

        assertFalse(response.isSuccess());
        assertEquals("24", response.getResponseCode());
        assertEquals(PaymentStatus.FAILED, payment.getStatus());
        assertEquals(BookingStatus.PENDING, pendingBooking.getStatus());
        verify(bookingService, never()).generateTicketsForBooking(any(), any());
    }

    @Test
    void cancelPendingBooking_cancelsAndRestoresInventory() {
        Payment pendingPayment = new Payment();
        pendingPayment.setId(99L);
        pendingPayment.setBooking(pendingBooking);
        pendingPayment.setStatus(PaymentStatus.PENDING);

        when(userRepository.findByEmail("buyer@example.com")).thenReturn(Optional.of(participant));
        when(bookingRepository.findByIdForUpdate(45L)).thenReturn(Optional.of(pendingBooking));
        when(paymentRepository.findByBookingIdAndStatus(45L, PaymentStatus.PENDING))
                .thenReturn(List.of(pendingPayment));

        paymentService.cancelPendingBooking("buyer@example.com", 45L);

        assertEquals(BookingStatus.CANCELLED, pendingBooking.getStatus());
        assertNull(pendingBooking.getExpiresAt());
        assertEquals(PaymentStatus.CANCELLED, pendingPayment.getStatus());
        verify(bookingService).releaseBookingInventory(pendingBooking, FIXED_NOW);
    }
}
