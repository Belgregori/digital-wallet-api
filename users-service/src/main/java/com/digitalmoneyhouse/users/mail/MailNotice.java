package com.digitalmoneyhouse.users.mail;

public interface MailNotice {

    void sendVerificationCode(String email, String code);

    void sendPasswordReset(String email, String link);
}
