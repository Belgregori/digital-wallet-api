package com.digitalmoneyhouse.account.dto;

import com.digitalmoneyhouse.account.entity.Transaction;

import java.math.BigDecimal;
import java.time.Instant;

public record ActivityResponse(
        Long id,
        Long accountId,
        BigDecimal amount,
        Instant date,
        String description,
        String type,
        Long cardId,
        String originCvu,
        String originAlias,
        String destinationCvu,
        String destinationAlias,
        String holder
) {

    public ActivityResponse(
            Long id,
            Long accountId,
            BigDecimal amount,
            Instant date,
            String description,
            String type,
            Long cardId) {
        this(id, accountId, amount, date, description, type, cardId, null, null, null, null, null);
    }

    public static ActivityResponse from(Transaction transaction) {
        String type = transaction.getType() == null ? "MOVIMIENTO" : transaction.getType();
        return new ActivityResponse(
                transaction.getId(),
                transaction.getAccountId(),
                transaction.getAmount(),
                transaction.getCreatedAt(),
                transaction.getDescription(),
                type,
                transaction.getCardId(),
                transaction.getOriginCvu(),
                transaction.getOriginAlias(),
                transaction.getDestinationCvu(),
                transaction.getDestinationAlias(),
                transaction.getHolder()
        );
    }
}
