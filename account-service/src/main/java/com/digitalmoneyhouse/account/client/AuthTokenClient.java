package com.digitalmoneyhouse.account.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "auth-service", contextId = "authTokenClient")
public interface AuthTokenClient {

    @GetMapping("/internal/tokens/revoked")
    RevokedTokenResponse revoked(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization);
}
