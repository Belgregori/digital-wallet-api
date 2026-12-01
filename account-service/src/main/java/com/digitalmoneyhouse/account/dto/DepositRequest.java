package com.digitalmoneyhouse.account.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record DepositRequest(
        @NotNull(message = "El monto es obligatorio")
        @DecimalMin(value = "0.01", message = "El monto debe ser mayor a cero")
        @Digits(integer = 17, fraction = 2, message = "El monto admite hasta dos decimales")
        BigDecimal amount,

        @NotNull(message = "La tarjeta es obligatoria")
        Long cardId,

        @Size(max = 140, message = "El detalle admite hasta 140 caracteres")
        String description
) {
}
