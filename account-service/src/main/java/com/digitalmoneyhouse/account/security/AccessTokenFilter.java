package com.digitalmoneyhouse.account.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class AccessTokenFilter extends OncePerRequestFilter {

    public static final String EMAIL_ATTRIBUTE = "authenticatedEmail";

    private final JwtTokenService jwtTokenService;
    private final TokenRevocationChecker tokenRevocationChecker;

    public AccessTokenFilter(JwtTokenService jwtTokenService, TokenRevocationChecker tokenRevocationChecker) {
        this.jwtTokenService = jwtTokenService;
        this.tokenRevocationChecker = tokenRevocationChecker;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/internal/")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs")
                || path.startsWith("/webjars/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            writeForbidden(response, "No tenés permiso para acceder");
            return;
        }
        String token = header.substring(7).trim();
        switch (jwtTokenService.inspect(token)) {
            case EXPIRED -> {
                writeForbidden(response, "El token está vencido");
                return;
            }
            case INVALID -> {
                writeForbidden(response, "No tenés permiso para acceder");
                return;
            }
            case VALID -> request.setAttribute(EMAIL_ATTRIBUTE, jwtTokenService.extractEmail(token));
        }
        try {
            if (tokenRevocationChecker.isRevoked(token)) {
                writeForbidden(response, "El token no es válido");
                return;
            }
        } catch (RuntimeException exception) {
            writeError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Internal Server Error", "Error interno del servidor");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private void writeForbidden(HttpServletResponse response, String message) throws IOException {
        writeError(response, HttpServletResponse.SC_FORBIDDEN, "Forbidden", message);
    }

    private void writeError(HttpServletResponse response, int status, String error, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(
                "{\"status\":" + status + ",\"error\":\"" + error + "\",\"message\":\"" + message + "\"}");
    }
}
