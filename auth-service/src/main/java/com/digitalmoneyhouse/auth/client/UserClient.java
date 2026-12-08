package com.digitalmoneyhouse.auth.client;

import com.digitalmoneyhouse.auth.dto.CredentialVerificationRequest;
import com.digitalmoneyhouse.auth.dto.ForgotPasswordRequest;
import com.digitalmoneyhouse.auth.dto.MessageResponse;
import com.digitalmoneyhouse.auth.dto.ResetPasswordRequest;
import com.digitalmoneyhouse.auth.dto.VerifiedUserResponse;
import com.digitalmoneyhouse.auth.dto.VerifyEmailRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "users-service")
public interface UserClient {

    @PostMapping("/internal/credentials/verify")
    VerifiedUserResponse verify(@RequestBody CredentialVerificationRequest request);

    @PostMapping("/internal/password/forgot")
    MessageResponse forgot(@RequestBody ForgotPasswordRequest request);

    @PostMapping("/internal/password/reset")
    MessageResponse reset(@RequestBody ResetPasswordRequest request);

    @PostMapping("/internal/email/verify")
    MessageResponse verifyEmail(@RequestBody VerifyEmailRequest request);
}
