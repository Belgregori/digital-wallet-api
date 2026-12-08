package com.digitalmoneyhouse.users.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VerifyEmailRequest(
        @NotBlank(message = "El email es obligatorio")
        @Email(message = "El email no es válido")
        @Size(max = 100, message = "El email admite hasta 100 caracteres")
        String email,

        @NotBlank(message = "El código es obligatorio")
        String code
) {
}
