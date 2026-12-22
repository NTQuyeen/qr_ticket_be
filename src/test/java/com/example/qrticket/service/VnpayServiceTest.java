package com.example.qrticket.service;

import com.example.qrticket.config.VnpayProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class VnpayServiceTest {

    private VnpayProperties properties;
    private VnpayService vnpayService;

    @BeforeEach
    void setUp() {
        properties = new VnpayProperties();
        properties.setTmnCode("TESTTMN01");
        properties.setHashSecret("SECRETKEY1234567890ABCDEF1234567890");
        properties.setPayUrl("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html");
        properties.setReturnUrl("http://10.0.2.2:8080/api/payments/vnpay/return");
        vnpayService = new VnpayService(properties);
    }

    @Test
    void createPaymentUrl_containsValidSignedParametersAndPassesVerifySignature() {
        LocalDateTime created = LocalDateTime.of(2026, 12, 20, 22, 0, 0);
        LocalDateTime expires = LocalDateTime.of(2026, 12, 20, 22, 10, 0);

        String url = vnpayService.createPaymentUrl(
                "VNP4520261220220000",
                new BigDecimal("500000"),
                "Thanh toan don ve BK-123456",
                "127.0.0.1",
                created,
                expires);

        assertTrue(url.startsWith("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html?"));

        Map<String, String> params = parseQueryParams(url);
        assertEquals("2.1.0", params.get("vnp_Version"));
        assertEquals("pay", params.get("vnp_Command"));
        assertEquals("TESTTMN01", params.get("vnp_TmnCode"));
        assertEquals("50000000", params.get("vnp_Amount"));
        assertEquals("VND", params.get("vnp_CurrCode"));
        assertEquals("VNP4520261220220000", params.get("vnp_TxnRef"));
        assertEquals("20261220220000", params.get("vnp_CreateDate"));
        assertEquals("20261220221000", params.get("vnp_ExpireDate"));
        assertNotNull(params.get("vnp_SecureHash"));
        assertTrue(vnpayService.verifySignature(params));
    }

    @Test
    void verifySignature_returnsFalseWhenAmountIsTampered() {
        String url = vnpayService.createPaymentUrl(
                "VNP4520261220220001",
                new BigDecimal("500000"),
                "Thanh toan don ve BK-123456",
                "127.0.0.1",
                LocalDateTime.of(2026, 12, 20, 22, 0, 0),
                LocalDateTime.of(2026, 12, 20, 22, 10, 0));

        Map<String, String> params = parseQueryParams(url);
        params.put("vnp_Amount", "100");

        assertFalse(vnpayService.verifySignature(params));
    }

    @Test
    void verifySignature_returnsFalseWhenSecureHashIsMissingOrWrong() {
        Map<String, String> params = new HashMap<>();
        params.put("vnp_TxnRef", "VNP123");
        params.put("vnp_Amount", "50000000");

        assertFalse(vnpayService.verifySignature(params));

        params.put("vnp_SecureHash", "deadbeef");
        assertFalse(vnpayService.verifySignature(params));
    }

    @Test
    void createPaymentUrl_normalizesIpv6LocalhostToIpv4() {
        String url = vnpayService.createPaymentUrl(
                "VNP4520261220220002",
                new BigDecimal("100000"),
                "Order BK-1",
                "0:0:0:0:0:0:0:1",
                LocalDateTime.of(2026, 12, 20, 22, 0, 0),
                LocalDateTime.of(2026, 12, 20, 22, 10, 0));

        Map<String, String> params = parseQueryParams(url);
        assertEquals("127.0.0.1", params.get("vnp_IpAddr"));
    }

    @Test
    void createPaymentUrl_throwsWhenCredentialsMissing() {
        properties.setTmnCode("");
        properties.setHashSecret("");

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> vnpayService.createPaymentUrl(
                        "VNP1",
                        new BigDecimal("100000"),
                        "Order BK-1",
                        "127.0.0.1",
                        LocalDateTime.now(),
                        LocalDateTime.now().plusMinutes(10)));

        assertTrue(ex.getMessage().contains("VNPay"));
    }

    private Map<String, String> parseQueryParams(String url) {
        String query = URI.create(url).getRawQuery();
        Map<String, String> map = new HashMap<>();
        for (String pair : query.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.US_ASCII);
                String val = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.US_ASCII);
                map.put(key, val);
            }
        }
        return map;
    }
}
