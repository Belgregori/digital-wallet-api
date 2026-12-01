package com.digitalmoneyhouse.auth.controller;

import com.digitalmoneyhouse.auth.service.TokenBlacklist;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Hidden
@RestController
@RequestMapping("/internal/tokens")
public class InternalTokenController {

    private final TokenBlacklist tokenBlacklist;

    public InternalTokenController(TokenBlacklist tokenBlacklist) {
        this.tokenBlacklist = tokenBlacklist;
    }

    @GetMapping("/revoked")
    public Map<String, Boolean> revoked(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return Map.of("revoked", true);
        }
        String token = authorization.substring(7).trim();
        return Map.of("revoked", tokenBlacklist.isBlacklisted(token));
    }
}
