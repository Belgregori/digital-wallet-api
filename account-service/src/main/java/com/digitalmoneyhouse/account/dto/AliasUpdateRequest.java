package com.digitalmoneyhouse.account.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AliasUpdateRequest(
        @NotBlank(message = "El alias es obligatorio")
        @Size(max = 255, message = "El alias admite hasta 255 caracteres")
        @Pattern(regexp = "^[a-z]+\\.[a-z]+\\.[a-z]+$", message = "El alias debe ser tres palabras separadas por puntos")
        String alias
) {
}
