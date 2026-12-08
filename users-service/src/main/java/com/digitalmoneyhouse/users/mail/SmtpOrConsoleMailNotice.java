package com.digitalmoneyhouse.users.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Component
public class SmtpOrConsoleMailNotice implements MailNotice {

    private static final Logger log = LoggerFactory.getLogger(SmtpOrConsoleMailNotice.class);

    private final String host;
    private final int port;
    private final String username;
    private final String password;
    private final String from;

    public SmtpOrConsoleMailNotice(
            @Value("${SMTP_HOST:}") String host,
            @Value("${SMTP_PORT:587}") int port,
            @Value("${SMTP_USERNAME:}") String username,
            @Value("${SMTP_PASSWORD:}") String password,
            @Value("${app.mail.from}") String from) {
        this.host = host;
        this.port = port;
        this.username = username;
        this.password = password;
        this.from = from;
    }

    @Override
    public void sendVerificationCode(String email, String code) {
        String text = "Tu código de verificación de Digital Money House es " + code + ". Vence en 15 minutos.";
        deliver(email, "Verificá tu correo", text, "X-Verification-Code", code);
    }

    @Override
    public void sendPasswordReset(String email, String link) {
        String text = "Para restablecer tu contraseña abrí este enlace (vence en 30 minutos): " + link;
        deliver(email, "Restablecer contraseña", text, "X-Password-Reset-Link", link);
    }

    private void deliver(String email, String subject, String text, String localHeader, String localValue) {
        if (host == null || host.isBlank()) {
            log.info("SMTP no configurado. {} para {}: {}", subject, email, text);
            expose(localHeader, localValue);
            return;
        }
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(host);
        sender.setPort(port);
        if (username != null && !username.isBlank()) {
            sender.setUsername(username);
            sender.setPassword(password);
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject(subject);
        message.setText(text);
        sender.send(message);
    }

    private void expose(String header, String value) {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servlet && servlet.getResponse() != null) {
            servlet.getResponse().setHeader(header, value);
        }
    }
}
