package com.digitalmoneyhouse.auth.exception;

public class ExpiredTokenException extends UnauthorizedException {

    public ExpiredTokenException(String message) {
        super(message);
    }
}
