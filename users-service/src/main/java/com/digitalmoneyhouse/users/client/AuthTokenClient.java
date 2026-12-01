package com.digitalmoneyhouse.users.client;

import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(name = "auth-service", contextId = "authTokenClient")
public interface AuthTokenClient {

    @GetMapping("/internal/tokens/revoked")
    RevokedTokenResponse revoked(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization);
}
