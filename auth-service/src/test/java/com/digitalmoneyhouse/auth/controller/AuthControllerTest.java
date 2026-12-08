package com.digitalmoneyhouse.auth.controller;

import com.digitalmoneyhouse.auth.dto.LoginResponse;
import com.digitalmoneyhouse.auth.exception.ForbiddenException;
import com.digitalmoneyhouse.auth.exception.GlobalExceptionHandler;
import com.digitalmoneyhouse.auth.exception.ResourceNotFoundException;
import com.digitalmoneyhouse.auth.exception.UnauthorizedException;
import com.digitalmoneyhouse.auth.exception.ValidationException;
import com.digitalmoneyhouse.auth.service.AuthService;
import com.digitalmoneyhouse.auth.service.JwtService;
import com.digitalmoneyhouse.auth.service.TokenBlacklist;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
        controllers = {AuthController.class, LogoutController.class},
        excludeAutoConfiguration = SecurityAutoConfiguration.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
@TestPropertySource(properties = "internal.api-key=test-internal-key")
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private TokenBlacklist tokenBlacklist;

    @Test
    void loginReturnsToken() throws Exception {
        when(authService.login(any())).thenReturn(new LoginResponse("jwt-token"));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ana@example.com","password":"secreta12"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-token"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void loginReturns401WhenCredentialsAreWrong() throws Exception {
        when(authService.login(any())).thenThrow(new UnauthorizedException("Email o contraseña incorrectos"));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ana@example.com","password":"secreta12"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Email o contraseña incorrectos"));
    }

    @Test
    void loginReturns400WhenEmailIsInvalid() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"no-es-email","password":"secreta12"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("email")));
    }

    @Test
    void logoutReturns401WhenTokenIsExpired() throws Exception {
        doThrow(new UnauthorizedException("El token está vencido"))
                .when(authService).logout("Bearer vencido");

        mockMvc.perform(post("/user/logout").header("Authorization", "Bearer vencido"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("El token está vencido"));
    }

    @Test
    void logoutReturns200() throws Exception {
        mockMvc.perform(post("/user/logout").header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Sesión cerrada"));
    }

    @Test
    void logoutReturns400WithoutToken() throws Exception {
        doThrow(new ValidationException("El token es obligatorio")).when(authService).logout(null);

        mockMvc.perform(post("/user/logout"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void loginReturns403WhenTheEmailIsNotVerified() throws Exception {
        when(authService.login(any())).thenThrow(
                new ForbiddenException("Tenés que verificar tu correo antes de iniciar sesión"));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ana@example.com","password":"secreta12"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Tenés que verificar tu correo antes de iniciar sesión"));
    }

    @Test
    void forgotPasswordReturns404WhenTheEmailDoesNotExist() throws Exception {
        doThrow(new ResourceNotFoundException("El email no está registrado")).when(authService).forgotPassword(any());

        mockMvc.perform(post("/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ana@example.com"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("El email no está registrado"));
    }

    @Test
    void resetPasswordReturns400WhenTheTokenIsInvalid() throws Exception {
        doThrow(new ValidationException("El token no es válido o está vencido")).when(authService).resetPassword(any());

        mockMvc.perform(post("/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"vencido","newPassword":"nuevaClave1","confirmPassword":"nuevaClave1"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("El token no es válido o está vencido"));
    }

    @Test
    void verifyEmailReturns200() throws Exception {
        mockMvc.perform(post("/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"ana@example.com","code":"123456"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Correo verificado"));
    }
}
