package com.digitalmoneyhouse.account.service;

import com.digitalmoneyhouse.account.exception.InvalidCardException;

import java.time.YearMonth;

public final class CardDates {

    private CardDates() {
    }

    public static void rejectIfExpired(String expirationDate) {
        if (expirationDate == null || !expirationDate.matches("\\d{2}/\\d{2}")) {
            throw new InvalidCardException("La tarjeta está vencida");
        }
        String[] parts = expirationDate.split("/");
        YearMonth expiration = YearMonth.of(2000 + Integer.parseInt(parts[1]), Integer.parseInt(parts[0]));
        if (expiration.isBefore(YearMonth.now())) {
            throw new InvalidCardException("La tarjeta está vencida");
        }
    }
}
