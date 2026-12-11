package com.digitalmoneyhouse.account.service;

import com.digitalmoneyhouse.account.entity.Transaction;
import com.digitalmoneyhouse.account.exception.ValidationException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.function.Predicate;

public final class ActivityCriteria {

    static final ZoneId ZONE = ZoneId.of("America/Argentina/Buenos_Aires");
    private static final BigDecimal THOUSAND = new BigDecimal("1000");
    private static final BigDecimal FIVE_THOUSAND = new BigDecimal("5000");
    private static final BigDecimal TWENTY_THOUSAND = new BigDecimal("20000");
    private static final BigDecimal HUNDRED_THOUSAND = new BigDecimal("100000");

    private ActivityCriteria() {
    }

    public static Predicate<Transaction> of(ActivityFilter filter, Clock clock) {
        ActivityFilter values = filter == null ? ActivityFilter.none() : filter;
        String period = blankToNull(values.period());
        String from = blankToNull(values.from());
        String to = blankToNull(values.to());
        String type = blankToNull(values.type());
        String amountRange = blankToNull(values.amountRange());
        if (period != null && (from != null || to != null)) {
            throw new ValidationException("Indicá un período o un rango de fechas");
        }
        if ((from == null) != (to == null)) {
            throw new ValidationException("Indicá la fecha desde y hasta");
        }
        Instant start = null;
        Instant end = null;
        boolean endInclusive = false;
        if (period != null) {
            ZonedDateTime now = ZonedDateTime.now(clock);
            switch (period) {
                case "today" -> {
                    start = now.toLocalDate().atStartOfDay(ZONE).toInstant();
                    end = start.plus(java.time.Duration.ofDays(1));
                }
                case "yesterday" -> {
                    end = now.toLocalDate().atStartOfDay(ZONE).toInstant();
                    start = end.minus(java.time.Duration.ofDays(1));
                }
                case "last_week" -> {
                    start = now.minusDays(7).toInstant();
                    end = now.toInstant();
                    endInclusive = true;
                }
                case "last_15_days" -> {
                    start = now.minusDays(15).toInstant();
                    end = now.toInstant();
                    endInclusive = true;
                }
                case "last_month" -> {
                    start = now.minusMonths(1).toInstant();
                    end = now.toInstant();
                    endInclusive = true;
                }
                case "last_3_months" -> {
                    start = now.minusMonths(3).toInstant();
                    end = now.toInstant();
                    endInclusive = true;
                }
                default -> throw new ValidationException("El período no es válido");
            }
        }
        if (from != null) {
            LocalDate fromDate = parseDate(from);
            LocalDate toDate = parseDate(to);
            if (fromDate.isAfter(toDate)) {
                throw new ValidationException("La fecha desde no puede ser posterior a hasta");
            }
            start = fromDate.atStartOfDay(ZONE).toInstant();
            end = toDate.plusDays(1).atStartOfDay(ZONE).toInstant();
        }
        String normalizedType = null;
        if (type != null) {
            normalizedType = type.toUpperCase();
            if (!"INGRESO".equals(normalizedType) && !"EGRESO".equals(normalizedType)
                    && !"SALIENTE".equals(normalizedType) && !"ENTRANTE".equals(normalizedType)) {
                throw new ValidationException("El tipo debe ser INGRESO o EGRESO");
            }
        }
        if (amountRange != null && !isKnownRange(amountRange)) {
            throw new ValidationException("El rango de monto no es válido");
        }
        if (values.minAmount() != null && values.maxAmount() != null
                && values.minAmount().compareTo(values.maxAmount()) > 0) {
            throw new ValidationException("El monto mínimo no puede ser mayor que el máximo");
        }
        Instant rangeStart = start;
        Instant rangeEnd = end;
        boolean includeEnd = endInclusive;
        String expectedType = normalizedType;
        return transaction -> matchesDate(transaction, rangeStart, rangeEnd, includeEnd)
                && matchesType(transaction, expectedType)
                && matchesAmount(transaction, amountRange, values.minAmount(), values.maxAmount());
    }

    private static boolean isKnownRange(String amountRange) {
        return "0_1000".equals(amountRange)
                || "1000_5000".equals(amountRange)
                || "5000_20000".equals(amountRange)
                || "20000_100000".equals(amountRange)
                || "over_100000".equals(amountRange);
    }

    private static boolean matchesDate(Transaction transaction, Instant start, Instant end, boolean includeEnd) {
        if (start == null) {
            return true;
        }
        Instant createdAt = transaction.getCreatedAt();
        if (createdAt.isBefore(start)) {
            return false;
        }
        if (includeEnd) {
            return !createdAt.isAfter(end);
        }
        return createdAt.isBefore(end);
    }

    private static boolean matchesType(Transaction transaction, String type) {
        if (type == null) {
            return true;
        }
        String actual = transaction.getType();
        if ("EGRESO".equals(type)) {
            return "EGRESO".equals(actual) || "SALIENTE".equals(actual);
        }
        if ("INGRESO".equals(type)) {
            return "INGRESO".equals(actual) || "ENTRANTE".equals(actual);
        }
        return type.equals(actual);
    }

    private static boolean matchesAmount(
            Transaction transaction, String amountRange, BigDecimal minAmount, BigDecimal maxAmount) {
        BigDecimal amount = transaction.getAmount();
        if (amountRange != null && !inBracket(amount, amountRange)) {
            return false;
        }
        if (minAmount != null && amount.compareTo(minAmount) < 0) {
            return false;
        }
        return maxAmount == null || amount.compareTo(maxAmount) <= 0;
    }

    private static boolean inBracket(BigDecimal amount, String amountRange) {
        return switch (amountRange) {
            case "0_1000" -> amount.compareTo(BigDecimal.ZERO) >= 0 && amount.compareTo(THOUSAND) <= 0;
            case "1000_5000" -> amount.compareTo(THOUSAND) > 0 && amount.compareTo(FIVE_THOUSAND) <= 0;
            case "5000_20000" -> amount.compareTo(FIVE_THOUSAND) > 0 && amount.compareTo(TWENTY_THOUSAND) <= 0;
            case "20000_100000" -> amount.compareTo(TWENTY_THOUSAND) > 0 && amount.compareTo(HUNDRED_THOUSAND) <= 0;
            case "over_100000" -> amount.compareTo(HUNDRED_THOUSAND) > 0;
            default -> false;
        };
    }

    private static LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            throw new ValidationException("La fecha no es válida");
        }
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
