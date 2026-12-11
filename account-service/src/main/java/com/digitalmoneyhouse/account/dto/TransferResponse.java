package com.digitalmoneyhouse.account.dto;

import com.digitalmoneyhouse.account.entity.Transaction;

import java.math.BigDecimal;
import java.time.Instant;

public record TransferResponse(
        Long id,
        Long accountId,
        BigDecimal amount,
        Instant date,
        String description,
        String type,
        String originCvu,
        String originAlias,
        String destinationCvu,
        String destinationAlias,
        String holder
) {

    public static TransferResponse from(Transaction transaction) {
        return new TransferResponse(
                transaction.getId(),
                transaction.getAccountId(),
                transaction.getAmount(),
                transaction.getCreatedAt(),
                transaction.getDescription(),
                transaction.getType(),
                transaction.getOriginCvu(),
                transaction.getOriginAlias(),
                transaction.getDestinationCvu(),
                transaction.getDestinationAlias(),
                transaction.getHolder());
    }
}
