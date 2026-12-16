package com.digitalmoneyhouse.account.controller;

import com.digitalmoneyhouse.account.dto.AccountDetailsResponse;
import com.digitalmoneyhouse.account.dto.ActivityResponse;
import com.digitalmoneyhouse.account.dto.TransactionResponse;
import com.digitalmoneyhouse.account.dto.TransferResponse;
import com.digitalmoneyhouse.account.exception.ForbiddenException;
import com.digitalmoneyhouse.account.exception.InsufficientFundsException;
import com.digitalmoneyhouse.account.exception.GlobalExceptionHandler;
import com.digitalmoneyhouse.account.exception.ResourceNotFoundException;
import com.digitalmoneyhouse.account.security.CurrentUser;
import com.digitalmoneyhouse.account.security.JwtTokenService;
import com.digitalmoneyhouse.account.security.TokenRevocationChecker;
import com.digitalmoneyhouse.account.service.AccountService;
import com.digitalmoneyhouse.account.service.ActivityFilter;
import com.digitalmoneyhouse.account.service.CardService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AccountController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
@TestPropertySource(properties = {
        "internal.api-key=test-internal-key",
        "jwt.secret=digital-money-house-auth-service-jwt-secret-key"
})
class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccountService accountService;

    @MockitoBean
    private CardService cardService;

    @MockitoBean
    private CurrentUser currentUser;

    @MockitoBean
    private JwtTokenService jwtTokenService;

    @MockitoBean
    private TokenRevocationChecker tokenRevocationChecker;

    @Test
    void returnsAvailableBalance() throws Exception {
        when(currentUser.email()).thenReturn("ana@example.com");
        when(accountService.getById(8L, "ana@example.com")).thenReturn(
                new AccountDetailsResponse(8L, 4L, "1234567890123456789012", "sol.luna.rio", new BigDecimal("150.50")));

        mockMvc.perform(get("/accounts/8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(150.50))
                .andExpect(jsonPath("$.cvu").value("1234567890123456789012"));
    }

    @Test
    void returnsTransactionsFromNewestToOldest() throws Exception {
        when(currentUser.email()).thenReturn("ana@example.com");
        when(accountService.listTransactions(eq(8L), eq("ana@example.com"), eq(5), any(ActivityFilter.class))).thenReturn(List.of(
                new TransactionResponse(3L, 8L, new BigDecimal("20.00"), Instant.parse("2026-11-19T15:00:00Z"), "nueva"),
                new TransactionResponse(1L, 8L, new BigDecimal("10.00"), Instant.parse("2026-11-19T10:00:00Z"), "vieja")));

        mockMvc.perform(get("/accounts/8/transactions").param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].description").value("nueva"))
                .andExpect(jsonPath("$[1].description").value("vieja"));
    }

    @Test
    void returnsActivityFromNewestToOldest() throws Exception {
        when(currentUser.email()).thenReturn("ana@example.com");
        when(accountService.listActivity(eq(8L), eq("ana@example.com"), any(ActivityFilter.class))).thenReturn(List.of(
                new ActivityResponse(3L, 8L, new BigDecimal("20.00"), Instant.parse("2026-11-19T15:00:00Z"), "nueva", "MOVIMIENTO", null),
                new ActivityResponse(1L, 8L, new BigDecimal("10.00"), Instant.parse("2026-11-19T10:00:00Z"), "vieja", "MOVIMIENTO", null)));

        mockMvc.perform(get("/accounts/8/activity"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].description").value("nueva"))
                .andExpect(jsonPath("$[1].description").value("vieja"));
    }

    @Test
    void returnsOneTransference() throws Exception {
        when(currentUser.email()).thenReturn("ana@example.com");
        when(accountService.getTransference(8L, 3L, "ana@example.com")).thenReturn(
                new ActivityResponse(3L, 8L, new BigDecimal("20.00"), Instant.parse("2026-11-19T15:00:00Z"), "ingreso", "INGRESO", 5L));

        mockMvc.perform(get("/accounts/8/activity/transferences/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("ingreso"))
                .andExpect(jsonPath("$.amount").value(20.00));
    }

    @Test
    void returns404WhenTheTransferenceDoesNotExist() throws Exception {
        when(currentUser.email()).thenReturn("ana@example.com");
        when(accountService.getTransference(8L, 99L, "ana@example.com"))
                .thenThrow(new ResourceNotFoundException("La transferencia no existe"));

        mockMvc.perform(get("/accounts/8/activity/transferences/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("La transferencia no existe"));
    }

    @Test
    void depositReturnsCreated() throws Exception {
        when(currentUser.email()).thenReturn("ana@example.com");
        when(accountService.deposit(org.mockito.ArgumentMatchers.eq(8L), org.mockito.ArgumentMatchers.eq("ana@example.com"), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new ActivityResponse(9L, 8L, new BigDecimal("100.00"), Instant.parse("2026-12-01T15:00:00Z"),
                        "Ingreso desde tarjeta DEBIT", "INGRESO", 5L));

        mockMvc.perform(post("/accounts/8/transferences")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount":100.00,"cardId":5}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("INGRESO"))
                .andExpect(jsonPath("$.amount").value(100.00));
    }

    @Test
    void returns404WhenAccountDoesNotExist() throws Exception {
        when(currentUser.email()).thenReturn("ana@example.com");
        when(accountService.getById(8L, "ana@example.com"))
                .thenThrow(new ResourceNotFoundException("La cuenta no existe"));

        mockMvc.perform(get("/accounts/8"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void returns403WhenUserDoesNotOwnTheAccount() throws Exception {
        when(currentUser.email()).thenReturn("otro@example.com");
        when(accountService.getById(8L, "otro@example.com"))
                .thenThrow(new ForbiddenException("No tenés permiso para ver esta cuenta"));

        mockMvc.perform(get("/accounts/8"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void transferReturnsCreated() throws Exception {
        when(currentUser.email()).thenReturn("ana@example.com");
        when(accountService.transfer(eq(8L), eq("ana@example.com"), eq("rio.mar.sol"), any()))
                .thenReturn(new TransferResponse(21L, 8L, new BigDecimal("30.00"), Instant.parse("2026-12-01T15:00:00Z"),
                        "Alquiler", "SALIENTE", "1111111111111111111111", "sol.luna.rio",
                        "9999999999999999999999", "rio.mar.sol", "otro@example.com"));

        mockMvc.perform(post("/accounts/8/transferences/rio.mar.sol")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":30.00,\"description\":\"Alquiler\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("SALIENTE"));
    }

    @Test
    void transferReturns410WhenFundsAreInsufficient() throws Exception {
        when(currentUser.email()).thenReturn("ana@example.com");
        when(accountService.transfer(eq(8L), eq("ana@example.com"), eq("rio.mar.sol"), any()))
                .thenThrow(new InsufficientFundsException("Fondos insuficientes"));

        mockMvc.perform(post("/accounts/8/transferences/rio.mar.sol")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":200.00}"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.message").value("Fondos insuficientes"));
    }

    @Test
    void returns400WhenIdIsNotNumeric() throws Exception {
        mockMvc.perform(get("/accounts/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
