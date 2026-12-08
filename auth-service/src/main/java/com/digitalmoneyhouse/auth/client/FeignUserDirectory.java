package com.digitalmoneyhouse.auth.client;

import com.digitalmoneyhouse.auth.dto.ForgotPasswordRequest;
import com.digitalmoneyhouse.auth.dto.ResetPasswordRequest;
import com.digitalmoneyhouse.auth.dto.VerifyEmailRequest;
import com.digitalmoneyhouse.auth.dto.CredentialVerificationRequest;
import com.digitalmoneyhouse.auth.exception.ForbiddenException;
import com.digitalmoneyhouse.auth.exception.ResourceNotFoundException;
import com.digitalmoneyhouse.auth.exception.UnauthorizedException;
import com.digitalmoneyhouse.auth.exception.ValidationException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class FeignUserDirectory implements UserDirectory {

    static final String INVALID_CREDENTIALS = "Email o contraseña incorrectos";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final UserClient userClient;

    public FeignUserDirectory(UserClient userClient) {
        this.userClient = userClient;
    }

    @Override
    public String authenticate(String email, String password) {
        try {
            return userClient.verify(new CredentialVerificationRequest(email, password)).email();
        } catch (FeignException.Forbidden exception) {
            throw new ForbiddenException(messageOf(exception, "Tenés que verificar tu correo antes de iniciar sesión"));
        } catch (FeignException.Unauthorized | FeignException.NotFound exception) {
            throw new UnauthorizedException(INVALID_CREDENTIALS);
        }
    }

    @Override
    public void requestPasswordReset(String email) {
        try {
            userClient.forgot(new ForgotPasswordRequest(email));
        } catch (FeignException.NotFound exception) {
            throw new ResourceNotFoundException(messageOf(exception, "El email no está registrado"));
        } catch (FeignException.BadRequest exception) {
            throw new ValidationException(messageOf(exception, "El email no es válido"));
        }
    }

    @Override
    public void resetPassword(String token, String newPassword, String confirmPassword) {
        try {
            userClient.reset(new ResetPasswordRequest(token, newPassword, confirmPassword));
        } catch (FeignException.BadRequest exception) {
            throw new ValidationException(messageOf(exception, "El token no es válido o está vencido"));
        }
    }

    @Override
    public void verifyEmail(String email, String code) {
        try {
            userClient.verifyEmail(new VerifyEmailRequest(email, code));
        } catch (FeignException.BadRequest exception) {
            throw new ValidationException(messageOf(exception, "El código es incorrecto o está vencido"));
        }
    }

    private static String messageOf(FeignException exception, String fallback) {
        byte[] body = exception.content();
        if (body == null || body.length == 0) {
            return fallback;
        }
        try {
            JsonNode message = MAPPER.readTree(body).get("message");
            if (message != null && !message.asText().isBlank()) {
                return message.asText();
            }
        } catch (IOException ignored) {
            return fallback;
        }
        return fallback;
    }
}
