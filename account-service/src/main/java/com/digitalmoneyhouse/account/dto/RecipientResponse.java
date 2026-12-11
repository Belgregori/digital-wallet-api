package com.digitalmoneyhouse.account.dto;

public record RecipientResponse(
        String holder,
        String cvu,
        String alias
) {
}
