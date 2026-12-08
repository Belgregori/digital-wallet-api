package com.digitalmoneyhouse.account.controller;

import com.digitalmoneyhouse.account.dto.AccountDetailsResponse;
import com.digitalmoneyhouse.account.dto.ActivityResponse;
import com.digitalmoneyhouse.account.dto.DepositRequest;
import com.digitalmoneyhouse.account.dto.AliasUpdateRequest;
import com.digitalmoneyhouse.account.dto.CardRequest;
import com.digitalmoneyhouse.account.dto.CardResponse;
import com.digitalmoneyhouse.account.dto.TransactionResponse;
import com.digitalmoneyhouse.account.security.CurrentUser;
import com.digitalmoneyhouse.account.service.AccountService;
import com.digitalmoneyhouse.account.service.ActivityFilter;
import com.digitalmoneyhouse.account.service.CardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/accounts")
public class AccountController {

    private final AccountService accountService;
    private final CardService cardService;
    private final CurrentUser currentUser;

    public AccountController(AccountService accountService, CardService cardService, CurrentUser currentUser) {
        this.accountService = accountService;
        this.cardService = cardService;
        this.currentUser = currentUser;
    }

    @GetMapping("/{id}")
    public AccountDetailsResponse getAccount(@PathVariable Long id) {
        return accountService.getById(id, currentUser.email());
    }

    @Operation(summary = "Historial de la cuenta, del más reciente al más antiguo. Los filtros son opcionales y se combinan.")
    @GetMapping("/{id}/activity")
    public List<ActivityResponse> activity(
            @PathVariable Long id,
            @Parameter(description = "today, yesterday, last_week, last_15_days, last_month o last_3_months")
            @RequestParam(required = false) String period,
            @Parameter(description = "Fecha inicial yyyy-MM-dd. Se usa junto con to, en lugar de period.")
            @RequestParam(required = false) String from,
            @Parameter(description = "Fecha final yyyy-MM-dd, inclusive.")
            @RequestParam(required = false) String to,
            @Parameter(description = "INGRESO o EGRESO")
            @RequestParam(required = false) String type,
            @Parameter(description = "0_1000, 1000_5000, 5000_20000, 20000_100000 o over_100000")
            @RequestParam(required = false) String amountRange,
            @Parameter(description = "Monto mínimo inclusive")
            @RequestParam(required = false) BigDecimal minAmount,
            @Parameter(description = "Monto máximo inclusive")
            @RequestParam(required = false) BigDecimal maxAmount) {
        return accountService.listActivity(id, currentUser.email(),
                new ActivityFilter(period, from, to, type, amountRange, minAmount, maxAmount));
    }

    @GetMapping("/{id}/activity/transferences/{transferenceId}")
    public ActivityResponse transference(@PathVariable Long id, @PathVariable Long transferenceId) {
        return accountService.getTransference(id, transferenceId, currentUser.email());
    }

    @PostMapping("/{id}/transferences")
    public ResponseEntity<ActivityResponse> deposit(@PathVariable Long id, @Valid @RequestBody DepositRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(accountService.deposit(id, currentUser.email(), request));
    }

    @Operation(summary = "Movimientos de la cuenta. Acepta los mismos filtros que /activity y el límite opcional.")
    @GetMapping("/{id}/transactions")
    public List<TransactionResponse> transactions(
            @PathVariable Long id,
            @Parameter(description = "Cantidad máxima de movimientos, después de filtrar")
            @RequestParam(required = false) Integer limit,
            @RequestParam(required = false) String period,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String amountRange,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount) {
        return accountService.listTransactions(id, currentUser.email(), limit,
                new ActivityFilter(period, from, to, type, amountRange, minAmount, maxAmount));
    }

    @PatchMapping("/{id}")
    public AccountDetailsResponse updateAlias(@PathVariable Long id, @Valid @RequestBody AliasUpdateRequest request) {
        return accountService.updateAlias(id, currentUser.email(), request.alias());
    }

    @PostMapping("/{id}/cards")
    public ResponseEntity<CardResponse> associateCard(@PathVariable Long id, @Valid @RequestBody CardRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cardService.associate(id, currentUser.email(), request));
    }
}
