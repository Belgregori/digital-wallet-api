package com.digitalmoneyhouse.users.controller;

import com.digitalmoneyhouse.users.dto.EmailRequest;
import com.digitalmoneyhouse.users.dto.MessageResponse;
import com.digitalmoneyhouse.users.dto.ResetPasswordRequest;
import com.digitalmoneyhouse.users.dto.VerifyEmailRequest;
import com.digitalmoneyhouse.users.service.UserService;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Hidden
@RestController
@RequestMapping("/internal")
public class InternalRecoveryController {

    private final UserService userService;

    public InternalRecoveryController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/password/forgot")
    public MessageResponse forgot(@Valid @RequestBody EmailRequest request) {
        userService.requestPasswordReset(request.email());
        return new MessageResponse("Enviamos el enlace para restablecer la contraseña");
    }

    @PostMapping("/password/reset")
    public MessageResponse reset(@Valid @RequestBody ResetPasswordRequest request) {
        userService.resetPassword(request.token(), request.newPassword(), request.confirmPassword());
        return new MessageResponse("Contraseña actualizada");
    }

    @PostMapping("/email/verify")
    public MessageResponse verify(@Valid @RequestBody VerifyEmailRequest request) {
        userService.verifyEmail(request.email(), request.code());
        return new MessageResponse("Correo verificado");
    }
}
