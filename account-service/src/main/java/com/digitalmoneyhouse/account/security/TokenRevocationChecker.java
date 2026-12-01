package com.digitalmoneyhouse.account.security;

public interface TokenRevocationChecker {

    boolean isRevoked(String token);
}
