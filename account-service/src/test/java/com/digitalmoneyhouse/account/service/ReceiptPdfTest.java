package com.digitalmoneyhouse.account.service;

import com.digitalmoneyhouse.account.dto.ActivityResponse;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ReceiptPdfTest {

    @Test
    void writesAPdfWithTheSameFieldsAsTheDetail() {
        ActivityResponse detail = new ActivityResponse(
                9L,
                8L,
                new BigDecimal("30.00"),
                Instant.parse("2026-12-11T15:00:00Z"),
                "Alquiler",
                "SALIENTE",
                null,
                "1234567890123456789012",
                "sol.luna.rio",
                "9999999999999999999999",
                "rio.mar.sol",
                "otro@example.com");

        String document = new String(ReceiptPdf.write(detail), StandardCharsets.ISO_8859_1);

        assertTrue(document.startsWith("%PDF"));
        assertTrue(document.contains("Alquiler"));
        assertTrue(document.contains("30.00"));
        assertTrue(document.contains("SALIENTE"));
        assertTrue(document.contains("rio.mar.sol"));
        assertTrue(document.contains("otro@example.com"));
    }
}
