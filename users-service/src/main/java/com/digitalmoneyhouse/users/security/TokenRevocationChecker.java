package com.digitalmoneyhouse.users.security;

public interface TokenRevocationChecker {

    boolean isRevoked(String token);
}
