package com.example.qrticket.service;

import com.example.qrticket.dto.booking.BookingResponse;
import com.example.qrticket.dto.payment.PaymentResponse;
import com.example.qrticket.dto.payment.VnpayCreateUrlResponse;
import com.example.qrticket.dto.payment.VnpayVerifyResponse;
import com.example.qrticket.entity.*;
import com.example.qrticket.repository.BookingRepository;
import com.example.qrticket.repository.PaymentRepository;
import com.example.qrticket.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PaymentService {

    private static final DateTimeFormatter TXN_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final BookingRepository bookingRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final BookingService bookingService;
    private final VnpayService vnpayService;
    private final Clock clock;

    @Autowired
    public PaymentService(
            BookingRepository bookingRepository,
            PaymentRepository paymentRepository,
            UserRepository userRepository,
            BookingService bookingService,
            VnpayService vnpayService) {
        this(bookingRepository, paymentRepository, userRepository, bookingService, vnpayService,
                Clock.systemDefaultZone());
    }

    PaymentService(
            BookingRepository bookingRepository,
            PaymentRepository paymentRepository,
            UserRepository userRepository,
            BookingService bookingService,
            VnpayService vnpayService,
            Clock clock) {
        this.bookingRepository = bookingRepository;
        this.paymentRepository = paymentRepository;
        this.userRepository = userRepository;
        this.bookingService = bookingService;
        this.vnpayService = vnpayService;
        this.clock = clock;
    }

    @Transactional(noRollbackFor = IllegalStateException.class)
    public VnpayCreateUrlResponse createVnpayUrl(String email, Long bookingId, String clientIp) {
        User user = getActiveUser(email);

        Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found with id: " + bookingId));

        checkOwnership(booking, user);

        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new IllegalStateException("Only PENDING bookings can initiate payment");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        if (booking.getExpiresAt() != null && now.isAfter(booking.getExpiresAt())) {
            expireLockedBooking(booking, now);
            throw new IllegalStateException("Booking payment window has expired");
        }

        if (booking.getTotalAmount() == null || booking.getTotalAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Free bookings do not require VNPay payment");
        }

        String transactionCode = generateTransactionCode(booking.getId(), now);

        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setAmount(booking.getTotalAmount());
        payment.setPaymentMethod(PaymentMethod.VNPAY);
        payment.setStatus(PaymentStatus.PENDING);
        payment.setTransactionCode(transactionCode);
        payment.setCreatedAt(now);
        payment.setUpdatedAt(now);
        payment = paymentRepository.save(payment);

        String orderInfo = "Thanh toan don ve " + booking.getBookingCode();
        String paymentUrl = vnpayService.createPaymentUrl(
                transactionCode,
                booking.getTotalAmount(),
                orderInfo,
                clientIp,
                now,
                booking.getExpiresAt());

        return new VnpayCreateUrlResponse(
                payment.getId(),
                booking.getId(),
                transactionCode,
                paymentUrl,
                vnpayService.getReturnUrl(),
                booking.getExpiresAt());
    }

    @Transactional
    public VnpayVerifyResponse verifyVnpayReturn(String email, Map<String, String> params) {
        User user = getActiveUser(email);
        return processVnpayReturn(params, user);
    }

    @Transactional
    public VnpayVerifyResponse verifyPublicVnpayReturn(Map<String, String> params) {
        return processVnpayReturn(params, null);
    }

    private VnpayVerifyResponse processVnpayReturn(Map<String, String> params, User authenticatedUser) {
        if (!vnpayService.verifySignature(params)) {
            throw new IllegalArgumentException("Invalid VNPay signature");
        }

        String txnRef = params.get("vnp_TxnRef");
        if (txnRef == null || txnRef.isBlank()) {
            throw new IllegalArgumentException("Missing vnp_TxnRef parameter");
        }

        Payment payment = paymentRepository.findByTransactionCode(txnRef)
                .orElseThrow(() -> new IllegalArgumentException("Payment transaction not found: " + txnRef));

        Booking booking = bookingRepository.findByIdForUpdate(payment.getBooking().getId())
                .orElseThrow(() -> new IllegalArgumentException("Booking not found"));

        if (authenticatedUser != null) {
            checkOwnership(booking, authenticatedUser);
        }

        // Validate amount matches payment * 100
        String rawAmount = params.get("vnp_Amount");
        long expectedVnpAmount = payment.getAmount().multiply(BigDecimal.valueOf(100)).longValueExact();
        long receivedVnpAmount;
        try {
            receivedVnpAmount = Long.parseLong(rawAmount);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid vnp_Amount parameter");
        }
        if (receivedVnpAmount != expectedVnpAmount) {
            throw new IllegalArgumentException("Payment amount mismatch");
        }

        String responseCode = params.get("vnp_ResponseCode");
        String transactionStatus = params.get("vnp_TransactionStatus");
        String gatewayTransactionNo = params.get("vnp_TransactionNo");
        String message = vnpayService.describeResponseCode(responseCode);
        boolean gatewaySucceeded = "00".equals(responseCode)
                && (transactionStatus == null || transactionStatus.isBlank() || "00".equals(transactionStatus));

        // Idempotency: if already PAID and CONFIRMED, return success without generating duplicate tickets
        if (payment.getStatus() == PaymentStatus.PAID && booking.getStatus() == BookingStatus.CONFIRMED) {
            BookingResponse response = bookingService.buildResponse(booking);
            return new VnpayVerifyResponse(true, "00", message, response);
        }

        LocalDateTime now = LocalDateTime.now(clock);
        payment.setGatewayResponseCode(responseCode);
        payment.setGatewayTransactionNo(gatewayTransactionNo);
        payment.setUpdatedAt(now);

        if (gatewaySucceeded) {
            if (booking.getStatus() != BookingStatus.PENDING) {
                throw new IllegalStateException("Booking is no longer pending and cannot be confirmed");
            }

            payment.setStatus(PaymentStatus.PAID);
            payment.setPaidAt(now);
            payment.setFailureReason(null);
            paymentRepository.save(payment);

            booking.setStatus(BookingStatus.CONFIRMED);
            booking.setExpiresAt(null);
            booking.setUpdatedAt(now);
            bookingRepository.save(booking);

            bookingService.generateTicketsForBooking(booking, now);

            BookingResponse bookingResponse = bookingService.buildResponse(booking);
            return new VnpayVerifyResponse(true, responseCode, message, bookingResponse);
        }

        // Payment failed or cancelled on VNPay — keep Booking PENDING if not yet expired so user can retry
        payment.setStatus(PaymentStatus.FAILED);
        payment.setFailureReason(message);
        paymentRepository.save(payment);

        if (booking.getStatus() == BookingStatus.PENDING
                && booking.getExpiresAt() != null
                && now.isAfter(booking.getExpiresAt())) {
            expireLockedBooking(booking, now);
        }

        BookingResponse bookingResponse = bookingService.buildResponse(booking);
        return new VnpayVerifyResponse(false, responseCode, message, bookingResponse);
    }

    @Transactional
    public void cancelPendingBooking(String email, Long bookingId) {
        User user = getActiveUser(email);

        Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found with id: " + bookingId));

        checkOwnership(booking, user);

        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new IllegalStateException("Booking has already been cancelled");
        }

        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new IllegalStateException("Only PENDING bookings can be cancelled via payment cancellation");
        }

        LocalDateTime now = LocalDateTime.now(clock);

        List<Payment> pendingPayments = paymentRepository.findByBookingIdAndStatus(
                booking.getId(),
                PaymentStatus.PENDING);
        for (Payment payment : pendingPayments) {
            payment.setStatus(PaymentStatus.CANCELLED);
            payment.setFailureReason("Cancelled by user");
            payment.setUpdatedAt(now);
        }
        if (!pendingPayments.isEmpty()) {
            paymentRepository.saveAll(pendingPayments);
        }

        bookingService.releaseBookingInventory(booking, now);

        booking.setStatus(BookingStatus.CANCELLED);
        booking.setExpiresAt(null);
        booking.setUpdatedAt(now);
        bookingRepository.save(booking);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getPaymentHistory(String email, Long bookingId) {
        User user = getActiveUser(email);

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found with id: " + bookingId));

        checkOwnership(booking, user);

        return paymentRepository.findByBookingIdOrderByCreatedAtDesc(bookingId)
                .stream()
                .map(PaymentResponse::fromEntity)
                .toList();
    }

    @Transactional
    public boolean expirePendingBookingById(Long bookingId) {
        Booking booking = bookingRepository.findByIdForUpdate(bookingId).orElse(null);
        if (booking == null || booking.getStatus() != BookingStatus.PENDING) {
            return false;
        }

        LocalDateTime now = LocalDateTime.now(clock);
        if (booking.getExpiresAt() == null || !now.isAfter(booking.getExpiresAt())) {
            return false;
        }

        expireLockedBooking(booking, now);
        return true;
    }

    private void expireLockedBooking(Booking booking, LocalDateTime now) {
        List<Payment> pendingPayments = paymentRepository.findByBookingIdAndStatus(
                booking.getId(),
                PaymentStatus.PENDING);
        for (Payment payment : pendingPayments) {
            payment.setStatus(PaymentStatus.EXPIRED);
            payment.setFailureReason("Booking payment window expired");
            payment.setUpdatedAt(now);
        }
        if (!pendingPayments.isEmpty()) {
            paymentRepository.saveAll(pendingPayments);
        }

        bookingService.releaseBookingInventory(booking, now);

        booking.setStatus(BookingStatus.CANCELLED);
        booking.setExpiresAt(null);
        booking.setUpdatedAt(now);
        bookingRepository.save(booking);
    }

    private User getActiveUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (!user.isActive()) {
            throw new AccessDeniedException("Your account is inactive");
        }
        return user;
    }

    private void checkOwnership(Booking booking, User user) {
        if (!booking.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to access this booking");
        }
    }

    private String generateTransactionCode(Long bookingId, LocalDateTime now) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "VNP" + bookingId + now.format(TXN_TIME_FORMAT) + suffix;
    }
}
