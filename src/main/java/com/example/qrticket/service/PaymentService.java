package com.example.qrticket.service;

import com.example.qrticket.dto.booking.BookingResponse;
import com.example.qrticket.dto.payment.PaymentResponse;
import com.example.qrticket.dto.payment.VnpayCreateUrlResponse;
import com.example.qrticket.dto.payment.VnpayVerifyResponse;
import com.example.qrticket.entity.*;
import com.example.qrticket.repository.BookingRepository;
import com.example.qrticket.repository.PaymentRepository;
import com.example.qrticket.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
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
        String orderInfo = "Thanh toan don ve " + booking.getBookingCode();

        // Build VNPay URL BEFORE persisting payment so misconfiguration cannot commit an orphan row
        String paymentUrl = vnpayService.createPaymentUrl(
                transactionCode,
                booking.getTotalAmount(),
                orderInfo,
                clientIp,
                now,
                booking.getExpiresAt());

        // Supersede any previous PENDING payment attempts for this booking
        List<Payment> existingPending = paymentRepository.findByBookingIdAndStatus(
                booking.getId(),
                PaymentStatus.PENDING);
        if (!existingPending.isEmpty()) {
            for (Payment oldPayment : existingPending) {
                oldPayment.setStatus(PaymentStatus.CANCELLED);
                oldPayment.setFailureReason("Superseded by newer payment attempt");
                oldPayment.setUpdatedAt(now);
            }
            paymentRepository.saveAll(existingPending);
        }

        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setAmount(booking.getTotalAmount());
        payment.setPaymentMethod(PaymentMethod.VNPAY);
        payment.setStatus(PaymentStatus.PENDING);
        payment.setTransactionCode(transactionCode);
        payment.setCreatedAt(now);
        payment.setUpdatedAt(now);
        payment = paymentRepository.save(payment);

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

    @Transactional
    public Map<String, String> processVnpayIpn(Map<String, String> params) {
        if (!vnpayService.verifySignature(params)) {
            return ipnResponse("97", "Invalid Signature");
        }
        if (!vnpayService.matchesTmnCode(params.get("vnp_TmnCode"))) {
            return ipnResponse("97", "Invalid TmnCode");
        }

        String txnRef = params.get("vnp_TxnRef");
        if (txnRef == null || txnRef.isBlank()) {
            return ipnResponse("01", "Order not Found");
        }

        Long bookingId = paymentRepository.findBookingIdByTransactionCode(txnRef).orElse(null);
        if (bookingId == null) {
            return ipnResponse("01", "Order not Found");
        }

        // Consistent lock order: bookings -> payments
        Booking booking = bookingRepository.findByIdForUpdate(bookingId).orElse(null);
        if (booking == null) {
            return ipnResponse("01", "Order not Found");
        }

        Payment payment = paymentRepository.findByTransactionCodeForUpdate(txnRef).orElse(null);
        if (payment == null) {
            return ipnResponse("01", "Order not Found");
        }

        if (!isValidVnpAmount(params.get("vnp_Amount"), payment.getAmount())) {
            return ipnResponse("04", "Invalid Amount");
        }

        if (payment.getStatus() == PaymentStatus.PAID
                || payment.getStatus() == PaymentStatus.REFUND_PENDING
                || payment.getStatus() == PaymentStatus.REFUNDED) {
            return ipnResponse("02", "Order already confirmed");
        }

        applyVnpayGatewayOutcome(params, booking, payment);
        return ipnResponse("00", "Confirm Success");
    }

    private VnpayVerifyResponse processVnpayReturn(Map<String, String> params, User authenticatedUser) {
        if (!vnpayService.verifySignature(params)) {
            throw new IllegalArgumentException("Invalid VNPay signature");
        }
        if (!vnpayService.matchesTmnCode(params.get("vnp_TmnCode"))) {
            throw new IllegalArgumentException("Invalid VNPay terminal code");
        }

        String txnRef = params.get("vnp_TxnRef");
        if (txnRef == null || txnRef.isBlank()) {
            throw new IllegalArgumentException("Missing vnp_TxnRef parameter");
        }

        // Scalar lookup avoids caching a stale Payment entity in Hibernate L1 before locking Booking
        Long bookingId = paymentRepository.findBookingIdByTransactionCode(txnRef)
                .orElseThrow(() -> new IllegalArgumentException("Payment transaction not found: " + txnRef));

        // Consistent lock order across all services: bookings -> payments -> ticket_types
        Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found"));

        if (authenticatedUser != null) {
            checkOwnership(booking, authenticatedUser);
        }

        Payment payment = paymentRepository.findByTransactionCodeForUpdate(txnRef)
                .orElseThrow(() -> new IllegalArgumentException("Payment transaction not found: " + txnRef));

        // Validate amount matches payment * 100
        if (!isValidVnpAmount(params.get("vnp_Amount"), payment.getAmount())) {
            throw new IllegalArgumentException("Payment amount mismatch");
        }

        String responseCode = params.get("vnp_ResponseCode");
        String message = vnpayService.describeResponseCode(responseCode);

        // Idempotency: if already PAID and CONFIRMED, return success without generating duplicate tickets
        if (payment.getStatus() == PaymentStatus.PAID && booking.getStatus() == BookingStatus.CONFIRMED) {
            BookingResponse response = bookingService.buildResponse(booking);
            return new VnpayVerifyResponse(true, "00", message, response);
        }

        // Idempotency: if already flagged for refund after late/duplicate payment, return consistent notice
        if (payment.getStatus() == PaymentStatus.REFUND_PENDING
                || payment.getStatus() == PaymentStatus.REFUNDED) {
            BookingResponse response = bookingService.buildResponse(booking);
            return new VnpayVerifyResponse(
                    false,
                    responseCode,
                    "Giao dịch đã được ghi nhận nhưng đơn đặt vé không còn hiệu lực. Hệ thống đã đánh dấu chờ hoàn tiền.",
                    response);
        }

        boolean confirmed = applyVnpayGatewayOutcome(params, booking, payment);
        BookingResponse bookingResponse = bookingService.buildResponse(booking);
        if (!confirmed && payment.getStatus() == PaymentStatus.REFUND_PENDING) {
            return new VnpayVerifyResponse(
                    false,
                    responseCode,
                    "Giao dịch đã được ghi nhận nhưng đơn đặt vé không còn hiệu lực. Hệ thống đã đánh dấu chờ hoàn tiền.",
                    bookingResponse);
        }
        return new VnpayVerifyResponse(confirmed, responseCode, message, bookingResponse);
    }

    private boolean applyVnpayGatewayOutcome(
            Map<String, String> params,
            Booking booking,
            Payment payment) {
        String responseCode = params.get("vnp_ResponseCode");
        String transactionStatus = params.get("vnp_TransactionStatus");
        String gatewayTransactionNo = params.get("vnp_TransactionNo");
        String message = vnpayService.describeResponseCode(responseCode);
        boolean gatewaySucceeded = "00".equals(responseCode)
                && (transactionStatus == null || transactionStatus.isBlank() || "00".equals(transactionStatus));

        LocalDateTime now = LocalDateTime.now(clock);
        payment.setGatewayResponseCode(responseCode);
        payment.setGatewayTransactionNo(gatewayTransactionNo);
        payment.setUpdatedAt(now);

        if (gatewaySucceeded) {
            if (booking.getStatus() != BookingStatus.PENDING) {
                // Preserve gateway proof instead of rolling back and losing reconciliation data
                log.warn(
                        "VNPay payment {} (gatewayTxn={}) succeeded after booking {} became {}; marking REFUND_PENDING",
                        payment.getTransactionCode(),
                        gatewayTransactionNo,
                        booking.getId(),
                        booking.getStatus());
                payment.setStatus(PaymentStatus.REFUND_PENDING);
                payment.setPaidAt(now);
                payment.setFailureReason(
                        "Payment succeeded after booking became " + booking.getStatus() + " (pending refund)");
                paymentRepository.save(payment);
                return false;
            }

            payment.setStatus(PaymentStatus.PAID);
            payment.setPaidAt(now);
            payment.setFailureReason(null);
            paymentRepository.save(payment);

            // Cancel any other stray PENDING payment attempts on this booking
            List<Payment> otherPending = paymentRepository.findByBookingIdAndStatus(
                    booking.getId(),
                    PaymentStatus.PENDING);
            for (Payment other : otherPending) {
                if (!other.getId().equals(payment.getId())) {
                    other.setStatus(PaymentStatus.CANCELLED);
                    other.setFailureReason("Another payment succeeded for this booking");
                    other.setUpdatedAt(now);
                }
            }
            if (!otherPending.isEmpty()) {
                paymentRepository.saveAll(otherPending);
            }

            booking.setStatus(BookingStatus.CONFIRMED);
            booking.setExpiresAt(null);
            booking.setUpdatedAt(now);
            bookingRepository.save(booking);

            bookingService.generateTicketsForBooking(booking, now);
            return true;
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
        return false;
    }

    private boolean isValidVnpAmount(String rawAmount, BigDecimal expectedAmount) {
        if (rawAmount == null || rawAmount.isBlank() || expectedAmount == null) {
            return false;
        }
        try {
            long expectedVnpAmount = expectedAmount.multiply(BigDecimal.valueOf(100)).longValueExact();
            long receivedVnpAmount = Long.parseLong(rawAmount.trim());
            return receivedVnpAmount == expectedVnpAmount;
        } catch (Exception ex) {
            return false;
        }
    }

    private Map<String, String> ipnResponse(String rspCode, String message) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("RspCode", rspCode);
        body.put("Message", message);
        return body;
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
