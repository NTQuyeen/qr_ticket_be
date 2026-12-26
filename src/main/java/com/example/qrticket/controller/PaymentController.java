package com.example.qrticket.controller;

import com.example.qrticket.dto.payment.PaymentResponse;
import com.example.qrticket.dto.payment.VnpayCreateUrlResponse;
import com.example.qrticket.dto.payment.VnpayVerifyResponse;
import com.example.qrticket.service.PaymentService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private static final Logger log = LoggerFactory.getLogger(PaymentController.class);

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/bookings/{bookingId}/vnpay-url")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<VnpayCreateUrlResponse> createVnpayUrl(
            @PathVariable Long bookingId,
            Authentication authentication,
            HttpServletRequest request) {
        String clientIp = extractClientIp(request);
        return ResponseEntity.ok(
                paymentService.createVnpayUrl(authentication.getName(), bookingId, clientIp));
    }

    @PostMapping("/vnpay/verify-return")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<VnpayVerifyResponse> verifyVnpayReturn(
            @RequestBody Map<String, String> params,
            Authentication authentication) {
        return ResponseEntity.ok(
                paymentService.verifyVnpayReturn(authentication.getName(), params));
    }

    @GetMapping(value = "/vnpay/return", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> handleBrowserVnpayReturn(
            @RequestParam Map<String, String> params) {
        try {
            VnpayVerifyResponse result = paymentService.verifyPublicVnpayReturn(params);
            String title = result.isSuccess() ? "Thanh toán thành công" : "Thanh toán chưa hoàn tất";
            String color = result.isSuccess() ? "#16a34a" : "#dc2626";
            String html = """
                    <!DOCTYPE html>
                    <html lang="vi">
                    <head><meta charset="UTF-8"><title>%s</title></head>
                    <body style="font-family:sans-serif;text-align:center;padding:48px;">
                      <h2 style="color:%s;">%s</h2>
                      <p>%s</p>
                      <p>Bạn có thể quay lại ứng dụng QR Ticket để xem chi tiết đơn vé.</p>
                    </body>
                    </html>
                    """.formatted(title, color, title, escapeHtml(result.getMessage()));
            return ResponseEntity.ok(html);
        } catch (Exception ex) {
            log.warn("VNPay browser return verification failed: {}", ex.getMessage());
            String html = """
                    <!DOCTYPE html>
                    <html lang="vi">
                    <head><meta charset="UTF-8"><title>Lỗi xác thực thanh toán</title></head>
                    <body style="font-family:sans-serif;text-align:center;padding:48px;">
                      <h2 style="color:#dc2626;">Không thể xác thực giao dịch VNPay</h2>
                      <p>Vui lòng quay lại ứng dụng QR Ticket để kiểm tra trạng thái đơn đặt vé.</p>
                    </body>
                    </html>
                    """;
            return ResponseEntity.badRequest().body(html);
        }
    }

    @GetMapping("/vnpay/ipn")
    public ResponseEntity<Map<String, String>> handleVnpayIpn(
            @RequestParam Map<String, String> params) {
        try {
            return ResponseEntity.ok(paymentService.processVnpayIpn(params));
        } catch (Exception ex) {
            log.error("Unhandled error while processing VNPay IPN", ex);
            return ResponseEntity.ok(Map.of("RspCode", "99", "Message", "Unknown error"));
        }
    }

    @PostMapping("/bookings/{bookingId}/cancel")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<Void> cancelPendingBooking(
            @PathVariable Long bookingId,
            Authentication authentication) {
        paymentService.cancelPendingBooking(authentication.getName(), bookingId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/bookings/{bookingId}")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<List<PaymentResponse>> getPaymentHistory(
            @PathVariable Long bookingId,
            Authentication authentication) {
        return ResponseEntity.ok(
                paymentService.getPaymentHistory(authentication.getName(), bookingId));
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private String escapeHtml(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
