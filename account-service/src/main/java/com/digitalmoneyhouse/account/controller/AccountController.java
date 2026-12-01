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
import com.digitalmoneyhouse.account.service.CardService;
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

    @GetMapping("/{id}/activity")
    public List<ActivityResponse> activity(@PathVariable Long id) {
        return accountService.listActivity(id, currentUser.email());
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

    @GetMapping("/{id}/transactions")
    public List<TransactionResponse> transactions(
            @PathVariable Long id,
            @RequestParam(required = false) Integer limit) {
        return accountService.listTransactions(id, currentUser.email(), limit);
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
