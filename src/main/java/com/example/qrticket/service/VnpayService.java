package com.example.qrticket.service;

import com.example.qrticket.config.VnpayProperties;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.TreeMap;

@Service
public class VnpayService {

    private static final DateTimeFormatter VNPAY_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final String VNPAY_VERSION = "2.1.0";
    private static final String VNPAY_COMMAND = "pay";

    private final VnpayProperties properties;

    public VnpayService(VnpayProperties properties) {
        this.properties = properties;
    }

    public String getReturnUrl() {
        return properties.getReturnUrl();
    }

    public boolean matchesTmnCode(String receivedTmnCode) {
        if (receivedTmnCode == null || receivedTmnCode.isBlank()) {
            return true;
        }
        String configured = properties.getTmnCode();
        if (configured == null || configured.isBlank()) {
            return false;
        }
        return configured.trim().equals(receivedTmnCode.trim());
    }

    public String createPaymentUrl(
            String txnRef,
            BigDecimal amount,
            String orderInfo,
            String clientIp,
            LocalDateTime createTime,
            LocalDateTime expireTime) {
        validateConfiguration();

        long vnpAmount = amount.multiply(BigDecimal.valueOf(100)).longValueExact();
        String safeIp = normalizeClientIp(clientIp);
        String safeOrderInfo = sanitizeOrderInfo(orderInfo);

        Map<String, String> params = new TreeMap<>();
        params.put("vnp_Version", VNPAY_VERSION);
        params.put("vnp_Command", VNPAY_COMMAND);
        params.put("vnp_TmnCode", properties.getTmnCode().trim());
        params.put("vnp_Amount", String.valueOf(vnpAmount));
        params.put("vnp_CurrCode", "VND");
        params.put("vnp_TxnRef", txnRef);
        params.put("vnp_OrderInfo", safeOrderInfo);
        params.put("vnp_OrderType", "other");
        params.put("vnp_Locale", "vn");
        params.put("vnp_ReturnUrl", properties.getReturnUrl().trim());
        params.put("vnp_IpAddr", safeIp);
        params.put("vnp_CreateDate", createTime.format(VNPAY_DATE_FORMAT));
        if (expireTime != null) {
            params.put("vnp_ExpireDate", expireTime.format(VNPAY_DATE_FORMAT));
        }

        StringBuilder hashData = new StringBuilder();
        StringBuilder query = new StringBuilder();

        boolean first = true;
        for (Map.Entry<String, String> entry : params.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (value == null || value.isEmpty()) {
                continue;
            }
            if (!first) {
                hashData.append('&');
                query.append('&');
            }
            first = false;

            String encodedValue = URLEncoder.encode(value, StandardCharsets.US_ASCII);
            String encodedKey = URLEncoder.encode(key, StandardCharsets.US_ASCII);

            hashData.append(key).append('=').append(encodedValue);
            query.append(encodedKey).append('=').append(encodedValue);
        }

        String secureHash = hmacSha512(properties.getHashSecret().trim(), hashData.toString());
        query.append("&vnp_SecureHash=").append(secureHash);

        return properties.getPayUrl().trim() + "?" + query;
    }

    public boolean verifySignature(Map<String, String> params) {
        if (params == null || params.isEmpty()) {
            return false;
        }
        String receivedHash = params.get("vnp_SecureHash");
        if (receivedHash == null || receivedHash.isBlank()) {
            return false;
        }
        if (properties.getHashSecret() == null || properties.getHashSecret().isBlank()) {
            return false;
        }

        Map<String, String> sorted = new TreeMap<>();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (key == null
                    || !key.startsWith("vnp_")
                    || "vnp_SecureHash".equals(key)
                    || "vnp_SecureHashType".equals(key)
                    || value == null
                    || value.isEmpty()) {
                continue;
            }
            sorted.put(key, value);
        }

        StringBuilder hashData = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, String> entry : sorted.entrySet()) {
            if (!first) {
                hashData.append('&');
            }
            first = false;
            hashData.append(entry.getKey())
                    .append('=')
                    .append(URLEncoder.encode(entry.getValue(), StandardCharsets.US_ASCII));
        }

        String expectedHash = hmacSha512(properties.getHashSecret().trim(), hashData.toString());
        return MessageDigest.isEqual(
                expectedHash.toLowerCase().getBytes(StandardCharsets.UTF_8),
                receivedHash.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    public String describeResponseCode(String responseCode) {
        if (responseCode == null) {
            return "Không nhận được mã phản hồi từ VNPay.";
        }
        return switch (responseCode) {
            case "00" -> "Thanh toán VNPay thành công.";
            case "07" -> "Giao dịch bị nghi ngờ (liên quan tới lừa đảo hoặc giao dịch bất thường).";
            case "09" -> "Thẻ hoặc tài khoản chưa đăng ký dịch vụ InternetBanking.";
            case "10" -> "Xác thực thông tin thẻ/tài khoản không đúng quá 3 lần.";
            case "11" -> "Đã hết hạn chờ thanh toán trên VNPay.";
            case "12" -> "Thẻ hoặc tài khoản của khách hàng bị khóa.";
            case "13" -> "Nhập sai mật khẩu xác thực giao dịch (OTP).";
            case "24" -> "Khách hàng đã hủy giao dịch thanh toán.";
            case "51" -> "Tài khoản không đủ số dư để thực hiện giao dịch.";
            case "65" -> "Tài khoản đã vượt quá hạn mức giao dịch trong ngày.";
            case "75" -> "Ngân hàng thanh toán đang bảo trì.";
            case "79" -> "Nhập sai mật khẩu thanh toán quá số lần quy định.";
            default -> "Thanh toán VNPay không thành công (mã lỗi: " + responseCode + ").";
        };
    }

    private void validateConfiguration() {
        if (properties.getTmnCode() == null || properties.getTmnCode().isBlank()
                || properties.getHashSecret() == null || properties.getHashSecret().isBlank()) {
            throw new IllegalStateException(
                    "VNPay Sandbox credentials (vnpay.tmn-code, vnpay.hash-secret) are not configured");
        }
    }

    private String normalizeClientIp(String ip) {
        if (ip == null || ip.isBlank() || ip.contains(":")) {
            return "127.0.0.1";
        }
        if (ip.contains(",")) {
            return ip.split(",")[0].trim();
        }
        return ip.trim();
    }

    private String sanitizeOrderInfo(String orderInfo) {
        if (orderInfo == null || orderInfo.isBlank()) {
            return "Thanh toan don ve QR Ticket";
        }
        return orderInfo.replaceAll("[^\\x20-\\x7E]", "").trim();
    }

    private String hmacSha512(String secretKey, String data) {
        try {
            Mac hmac = Mac.getInstance("HmacSHA512");
            SecretKeySpec secretKeySpec = new SecretKeySpec(
                    secretKey.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA512");
            hmac.init(secretKeySpec);
            byte[] hashBytes = hmac.doFinal(data.getBytes(StandardCharsets.UTF_8));

            StringBuilder hex = new StringBuilder(hashBytes.length * 2);
            for (byte b : hashBytes) {
                hex.append(String.format("%02x", b & 0xff));
            }
            return hex.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to sign VNPay request", ex);
        }
    }
}
