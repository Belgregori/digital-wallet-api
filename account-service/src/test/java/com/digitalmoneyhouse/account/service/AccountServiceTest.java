package com.digitalmoneyhouse.account.service;

import com.digitalmoneyhouse.account.dto.DepositRequest;
import com.digitalmoneyhouse.account.dto.TransferRequest;
import com.digitalmoneyhouse.account.entity.Account;
import com.digitalmoneyhouse.account.entity.Card;
import com.digitalmoneyhouse.account.entity.CardType;
import com.digitalmoneyhouse.account.entity.Transaction;
import com.digitalmoneyhouse.account.exception.ConflictException;
import com.digitalmoneyhouse.account.exception.InsufficientFundsException;
import com.digitalmoneyhouse.account.exception.InvalidCardException;
import com.digitalmoneyhouse.account.exception.ForbiddenException;
import com.digitalmoneyhouse.account.exception.ResourceNotFoundException;
import com.digitalmoneyhouse.account.exception.ValidationException;
import com.digitalmoneyhouse.account.repository.AccountRepository;
import com.digitalmoneyhouse.account.repository.CardRepository;
import com.digitalmoneyhouse.account.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private CardRepository cardRepository;

    @Mock
    private AccountIdentifierGenerator identifierGenerator;

    private AccountService accountService;

    @BeforeEach
    void setUp() {
        accountService = new AccountService(
                accountRepository,
                transactionRepository,
                cardRepository,
                identifierGenerator,
                Clock.fixed(Instant.parse("2026-12-08T18:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires")));
    }

    @Test
    void openAccountStoresZeroBalanceAndGeneratedIdentifiers() {
        when(identifierGenerator.generateCvu()).thenReturn("1234567890123456789012");
        when(identifierGenerator.generateAlias()).thenReturn("sol.luna.rio");
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> {
            Account account = invocation.getArgument(0);
            account.setUserId(account.getUserId());
            return withId(account, 8L);
        });

        var response = accountService.openAccount(4L, " Ana@Example.com ");

        assertEquals(8L, response.id());
        assertEquals(4L, response.userId());
        assertEquals("1234567890123456789012", response.cvu());
        assertEquals("sol.luna.rio", response.alias());
        assertEquals(new BigDecimal("0.00"), response.balance());
    }

    @Test
    void getByIdReturnsBalanceForTheOwner() {
        when(accountRepository.findById(8L)).thenReturn(Optional.of(account()));

        var response = accountService.getById(8L, "ana@example.com");

        assertEquals(new BigDecimal("150.50"), response.balance());
        assertEquals("1234567890123456789012", response.cvu());
    }

    @Test
    void getByIdRejectsAnotherUser() {
        when(accountRepository.findById(8L)).thenReturn(Optional.of(account()));

        assertThrows(ForbiddenException.class, () -> accountService.getById(8L, "otro@example.com"));
    }

    @Test
    void listTransactionsKeepsNewestFirstAndAppliesLimit() {
        when(accountRepository.findById(8L)).thenReturn(Optional.of(account()));
        when(transactionRepository.findByAccountIdOrderByCreatedAtDesc(8L)).thenReturn(List.of(
                transaction(3L, "mas nueva"),
                transaction(2L, "media"),
                transaction(1L, "mas vieja")));

        var all = accountService.listTransactions(8L, "ana@example.com", null);
        var latest = accountService.listTransactions(8L, "ana@example.com", 1);

        assertEquals(List.of(3L, 2L, 1L), all.stream().map(item -> item.id()).toList());
        assertEquals("mas nueva", latest.get(0).description());
    }

    @Test
    void listActivityReturnsTheWholeHistoryNewestFirst() {
        when(accountRepository.findById(8L)).thenReturn(Optional.of(account()));
        when(transactionRepository.findByAccountIdOrderByCreatedAtDesc(8L)).thenReturn(List.of(
                transaction(3L, "mas nueva"),
                transaction(1L, "mas vieja")));

        var activity = accountService.listActivity(8L, "ana@example.com");

        assertEquals(List.of(3L, 1L), activity.stream().map(item -> item.id()).toList());
        assertEquals("mas nueva", activity.get(0).description());
    }

    @Test
    void listActivityFiltersByTypePeriodAndAmount() {
        when(accountRepository.findById(8L)).thenReturn(Optional.of(account()));
        Transaction income = transaction(3L, "hoy");
        income.setType("INGRESO");
        income.setAmount(new BigDecimal("800.00"));
        income.setCreatedAt(Instant.parse("2026-12-08T15:00:00Z"));
        Transaction expense = transaction(2L, "egreso");
        expense.setType("EGRESO");
        expense.setAmount(new BigDecimal("800.00"));
        expense.setCreatedAt(Instant.parse("2026-12-08T15:00:00Z"));
        Transaction oldIncome = transaction(1L, "viejo");
        oldIncome.setType("INGRESO");
        oldIncome.setAmount(new BigDecimal("800.00"));
        oldIncome.setCreatedAt(Instant.parse("2026-12-01T15:00:00Z"));
        when(transactionRepository.findByAccountIdOrderByCreatedAtDesc(8L)).thenReturn(List.of(income, expense, oldIncome));

        var activity = accountService.listActivity(8L, "ana@example.com",
                new ActivityFilter("today", null, null, "INGRESO", "0_1000", null, null));

        assertEquals(List.of(3L), activity.stream().map(item -> item.id()).toList());
    }

    @Test
    void listActivityRejectsAnUnknownPeriod() {
        ValidationException exception = assertThrows(ValidationException.class, () -> accountService.listActivity(
                8L, "ana@example.com", new ActivityFilter("semana", null, null, null, null, null, null)));

        assertEquals("El período no es válido", exception.getMessage());
    }

    @Test
    void getTransferenceReturnsTheMovementOfThatAccount() {
        when(accountRepository.findById(8L)).thenReturn(Optional.of(account()));
        when(transactionRepository.findByIdAndAccountId(3L, 8L)).thenReturn(Optional.of(transaction(3L, "ingreso")));

        var detail = accountService.getTransference(8L, 3L, "ana@example.com");

        assertEquals(3L, detail.id());
        assertEquals("ingreso", detail.description());
    }

    @Test
    void getTransferenceReturnsNotFoundWhenItIsNotOnTheAccount() {
        when(accountRepository.findById(8L)).thenReturn(Optional.of(account()));
        when(transactionRepository.findByIdAndAccountId(99L, 8L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> accountService.getTransference(8L, 99L, "ana@example.com"));
    }

    @Test
    void depositAddsTheAmountAndStoresAnIncome() {
        Account account = account();
        when(accountRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(account));
        Card card = new Card();
        card.setAccountId(8L);
        card.setType(CardType.DEBIT);
        card.setExpirationDate("12/30");
        when(cardRepository.findById(5L)).thenReturn(Optional.of(card));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction saved = invocation.getArgument(0);
            try {
                var field = Transaction.class.getDeclaredField("id");
                field.setAccessible(true);
                field.set(saved, 9L);
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException(exception);
            }
            return saved;
        });

        var created = accountService.deposit(8L, "ana@example.com", new DepositRequest(new BigDecimal("100.00"), 5L, "Sueldo"));

        assertEquals(new BigDecimal("250.50"), account.getBalance());
        assertEquals("INGRESO", created.type());
        assertEquals(5L, created.cardId());
        assertEquals("Sueldo", created.description());
    }

    @Test
    void transferDebitsOriginAndCreditsDestination() {
        Account origin = account();
        Account target = otherAccount();
        when(accountRepository.findById(8L)).thenReturn(Optional.of(origin));
        when(accountRepository.findByAlias("rio.mar.sol")).thenReturn(Optional.of(target));
        when(accountRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(origin));
        when(accountRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(target));
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> {
            Transaction saved = invocation.getArgument(0);
            if (saved.getId() == null) {
                setTransactionId(saved, "SALIENTE".equals(saved.getType()) ? 21L : 20L);
            }
            return saved;
        });

        var response = accountService.transfer(8L, "ana@example.com", "RIO.MAR.SOL",
                new TransferRequest(new BigDecimal("50.00"), "Alquiler"));

        assertEquals(new BigDecimal("100.50"), origin.getBalance());
        assertEquals(new BigDecimal("50.00"), target.getBalance());
        assertEquals("SALIENTE", response.type());
        assertEquals("otro@example.com", response.holder());
        assertEquals("Alquiler", response.description());
    }

    @Test
    void transferRejectsAnUnknownDestination() {
        when(accountRepository.findById(8L)).thenReturn(Optional.of(account()));
        when(accountRepository.findByCvu("1234567890123456789011")).thenReturn(Optional.empty());

        ValidationException exception = assertThrows(ValidationException.class, () -> accountService.transfer(
                8L, "ana@example.com", "1234567890123456789011", new TransferRequest(new BigDecimal("10.00"), null)));

        assertEquals("La cuenta destino no existe", exception.getMessage());
    }

    @Test
    void transferRejectsInsufficientFunds() {
        when(accountRepository.findById(8L)).thenReturn(Optional.of(account()));
        when(accountRepository.findByAlias("rio.mar.sol")).thenReturn(Optional.of(otherAccount()));
        when(accountRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(account()));
        when(accountRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(otherAccount()));

        assertThrows(InsufficientFundsException.class, () -> accountService.transfer(
                8L, "ana@example.com", "rio.mar.sol", new TransferRequest(new BigDecimal("200.00"), null)));
    }

    @Test
    void recentRecipientsKeepsFiveDistinctDestinations() {
        when(accountRepository.findById(8L)).thenReturn(Optional.of(account()));
        Transaction repeated = outgoing(1L, "1111111111111111111111");
        Transaction secondCopy = outgoing(2L, "1111111111111111111111");
        Transaction other = outgoing(3L, "2222222222222222222222");
        when(transactionRepository.findByAccountIdAndTypeOrderByCreatedAtDesc(8L, "SALIENTE"))
                .thenReturn(List.of(repeated, secondCopy, other));

        var recipients = accountService.recentRecipients(8L, "ana@example.com");

        assertEquals(List.of("1111111111111111111111", "2222222222222222222222"),
                recipients.stream().map(item -> item.cvu()).toList());
    }

    @Test
    void depositRejectsACardFromAnotherAccount() {
        when(accountRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(account()));
        Card card = new Card();
        card.setAccountId(99L);
        card.setExpirationDate("12/30");
        when(cardRepository.findById(5L)).thenReturn(Optional.of(card));

        assertThrows(ValidationException.class,
                () -> accountService.deposit(8L, "ana@example.com", new DepositRequest(new BigDecimal("10.00"), 5L, null)));
    }

    @Test
    void depositRejectsAnExpiredCard() {
        when(accountRepository.findByIdForUpdate(8L)).thenReturn(Optional.of(account()));
        Card card = new Card();
        card.setAccountId(8L);
        card.setExpirationDate("01/20");
        when(cardRepository.findById(5L)).thenReturn(Optional.of(card));

        assertThrows(InvalidCardException.class,
                () -> accountService.deposit(8L, "ana@example.com", new DepositRequest(new BigDecimal("10.00"), 5L, null)));
    }

    @Test
    void updateAliasRejectsATakenAlias() {
        when(accountRepository.findById(8L)).thenReturn(Optional.of(account()));
        when(accountRepository.existsByAliasAndIdNot("rio.mar.sol", 8L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> accountService.updateAlias(8L, "ana@example.com", "rio.mar.sol"));
    }

    @Test
    void getByIdReturnsNotFoundWhenMissing() {
        when(accountRepository.findById(8L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> accountService.getById(8L, "ana@example.com"));
    }

    @Test
    void cvuHasTwentyTwoDigitsWhenGenerated() {
        AccountIdentifierGenerator generator = new AccountIdentifierGenerator(java.util.List.of("sol", "luna", "rio"));
        String cvu = generator.generateCvu();
        assertEquals(22, cvu.length());
        assertTrue(cvu.chars().allMatch(Character::isDigit));
    }

    private Account otherAccount() {
        Account account = new Account();
        account.setUserId(5L);
        account.setOwnerEmail("otro@example.com");
        account.setCvu("9999999999999999999999");
        account.setAlias("rio.mar.sol");
        account.setBalance(BigDecimal.ZERO);
        return withId(account, 9L);
    }

    private Transaction outgoing(Long id, String destinationCvu) {
        Transaction transaction = transaction(id, "envio");
        transaction.setType("SALIENTE");
        transaction.setDestinationCvu(destinationCvu);
        transaction.setDestinationAlias("destino.alias.uno");
        transaction.setHolder("otro@example.com");
        return transaction;
    }

    private void setTransactionId(Transaction transaction, Long id) {
        try {
            var field = Transaction.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(transaction, id);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private Account account() {
        Account account = new Account();
        account.setUserId(4L);
        account.setOwnerEmail("ana@example.com");
        account.setCvu("1234567890123456789012");
        account.setAlias("sol.luna.rio");
        account.setBalance(new BigDecimal("150.50"));
        return withId(account, 8L);
    }

    private Transaction transaction(Long id, String description) {
        Transaction transaction = new Transaction();
        transaction.setAccountId(8L);
        transaction.setAmount(new BigDecimal("10.00"));
        transaction.setCreatedAt(Instant.parse("2026-11-19T12:00:00Z"));
        transaction.setDescription(description);
        try {
            var field = Transaction.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(transaction, id);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
        return transaction;
    }

    private Account withId(Account account, Long id) {
        try {
            var field = Account.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(account, id);
            return account;
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
