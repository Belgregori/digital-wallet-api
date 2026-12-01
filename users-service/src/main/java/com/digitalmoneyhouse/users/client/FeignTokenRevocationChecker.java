package com.digitalmoneyhouse.users.client;

import com.digitalmoneyhouse.users.security.TokenRevocationChecker;
import org.springframework.stereotype.Component;

@Component
public class FeignTokenRevocationChecker implements TokenRevocationChecker {

    private final AuthTokenClient authTokenClient;

    public FeignTokenRevocationChecker(AuthTokenClient authTokenClient) {
        this.authTokenClient = authTokenClient;
    }

    @Override
    public boolean isRevoked(String token) {
        return authTokenClient.revoked("Bearer " + token).revoked();
    }
}
