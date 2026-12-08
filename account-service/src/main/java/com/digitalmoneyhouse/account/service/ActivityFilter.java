package com.digitalmoneyhouse.account.service;

import java.math.BigDecimal;

public record ActivityFilter(
        String period,
        String from,
        String to,
        String type,
        String amountRange,
        BigDecimal minAmount,
        BigDecimal maxAmount
) {
    public static ActivityFilter none() {
        return new ActivityFilter(null, null, null, null, null, null, null);
    }
}
