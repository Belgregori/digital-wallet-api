package com.digitalmoneyhouse.account.service;

import com.digitalmoneyhouse.account.entity.Transaction;
import com.digitalmoneyhouse.account.exception.ValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActivityCriteriaTest {

    private final Clock clock = Clock.fixed(
            Instant.parse("2026-12-08T18:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"));

    @Test
    void amountBracketsDoNotOverlap() {
        assertTrue(matches(amount("0.00"), range("0_1000")));
        assertTrue(matches(amount("1000.00"), range("0_1000")));
        assertFalse(matches(amount("1000.00"), range("1000_5000")));
        assertTrue(matches(amount("1000.01"), range("1000_5000")));
        assertTrue(matches(amount("5000.00"), range("1000_5000")));
        assertTrue(matches(amount("5000.01"), range("5000_20000")));
        assertTrue(matches(amount("20000.00"), range("5000_20000")));
        assertTrue(matches(amount("20000.01"), range("20000_100000")));
        assertTrue(matches(amount("100000.00"), range("20000_100000")));
        assertFalse(matches(amount("100000.00"), range("over_100000")));
        assertTrue(matches(amount("100000.01"), range("over_100000")));
    }

    @Test
    void minAndMaxCombineWithTheBracket() {
        Transaction transaction = amount("1500.00");
        assertTrue(matches(transaction, new ActivityFilter(null, null, null, null, "1000_5000", new BigDecimal("1400"), new BigDecimal("1600"))));
        assertFalse(matches(transaction, new ActivityFilter(null, null, null, null, "1000_5000", new BigDecimal("1600"), null)));
    }

    @Test
    void dateRangeIsInclusiveAndRejectsABadFormat() {
        Transaction inside = at("2026-12-02T15:00:00Z");
        Transaction outside = at("2026-12-04T02:00:00Z");
        ActivityFilter filter = new ActivityFilter(null, "2026-12-01", "2026-12-02", null, null, null, null);

        assertTrue(matches(inside, filter));
        assertFalse(matches(outside, filter));
        assertThrows(ValidationException.class, () -> ActivityCriteria.of(
                new ActivityFilter(null, "02-12-2026", "2026-12-03", null, null, null, null), clock));
    }

    @Test
    void rejectsPeriodTogetherWithDatesAndAnUnknownRange() {
        assertThrows(ValidationException.class, () -> ActivityCriteria.of(
                new ActivityFilter("today", "2026-12-01", "2026-12-02", null, null, null, null), clock));
        ValidationException exception = assertThrows(ValidationException.class, () -> ActivityCriteria.of(
                new ActivityFilter(null, null, null, null, "1_2", null, null), clock));
        assertEquals("El rango de monto no es válido", exception.getMessage());
    }

    private boolean matches(Transaction transaction, ActivityFilter filter) {
        return ActivityCriteria.of(filter, clock).test(transaction);
    }

    private ActivityFilter range(String amountRange) {
        return new ActivityFilter(null, null, null, null, amountRange, null, null);
    }

    private Transaction amount(String value) {
        Transaction transaction = at("2026-12-08T15:00:00Z");
        transaction.setAmount(new BigDecimal(value));
        return transaction;
    }

    private Transaction at(String instant) {
        Transaction transaction = new Transaction();
        transaction.setAccountId(8L);
        transaction.setAmount(new BigDecimal("10.00"));
        transaction.setCreatedAt(Instant.parse(instant));
        transaction.setDescription("movimiento");
        transaction.setType("INGRESO");
        return transaction;
    }
}
