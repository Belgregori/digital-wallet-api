package com.digitalmoneyhouse.auth.client;

public interface UserDirectory {

    String authenticate(String email, String password);

    void requestPasswordReset(String email);

    void resetPassword(String token, String newPassword, String confirmPassword);

    void verifyEmail(String email, String code);
}
