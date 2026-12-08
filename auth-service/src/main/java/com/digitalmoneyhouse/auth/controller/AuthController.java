package com.digitalmoneyhouse.auth.controller;

import com.digitalmoneyhouse.auth.dto.ForgotPasswordRequest;
import com.digitalmoneyhouse.auth.dto.LoginRequest;
import com.digitalmoneyhouse.auth.dto.LoginResponse;
import com.digitalmoneyhouse.auth.dto.MessageResponse;
import com.digitalmoneyhouse.auth.dto.ResetPasswordRequest;
import com.digitalmoneyhouse.auth.dto.VerifyEmailRequest;
import com.digitalmoneyhouse.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Autenticación")
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "Inicia sesión. Responde 403 si el correo todavía no fue verificado.")
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @Operation(summary = "Pide un enlace para restablecer la contraseña. 404 si el email no existe.")
    @PostMapping("/forgot-password")
    public MessageResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authService.forgotPassword(request);
        return new MessageResponse("Enviamos el enlace para restablecer la contraseña");
    }

    @Operation(summary = "Restablece la contraseña con el token del correo. 400 si no coincide o el token venció.")
    @PostMapping("/reset-password")
    public MessageResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return new MessageResponse("Contraseña actualizada");
    }

    @Operation(summary = "Confirma el código de 6 dígitos y marca el correo como verificado.")
    @PostMapping("/verify-email")
    public MessageResponse verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        authService.verifyEmail(request);
        return new MessageResponse("Correo verificado");
    }
}
