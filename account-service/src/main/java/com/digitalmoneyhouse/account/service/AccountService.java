package com.digitalmoneyhouse.account.service;

import com.digitalmoneyhouse.account.dto.AccountDetailsResponse;
import com.digitalmoneyhouse.account.dto.ActivityResponse;
import com.digitalmoneyhouse.account.dto.DepositRequest;
import com.digitalmoneyhouse.account.dto.RecipientResponse;
import com.digitalmoneyhouse.account.dto.TransactionResponse;
import com.digitalmoneyhouse.account.dto.TransferRequest;
import com.digitalmoneyhouse.account.dto.TransferResponse;
import com.digitalmoneyhouse.account.entity.Account;
import com.digitalmoneyhouse.account.entity.Card;
import com.digitalmoneyhouse.account.entity.Transaction;
import com.digitalmoneyhouse.account.exception.ConflictException;
import com.digitalmoneyhouse.account.exception.ForbiddenException;
import com.digitalmoneyhouse.account.exception.InsufficientFundsException;
import com.digitalmoneyhouse.account.exception.InvalidCardException;
import com.digitalmoneyhouse.account.exception.ResourceNotFoundException;
import com.digitalmoneyhouse.account.exception.ValidationException;
import com.digitalmoneyhouse.account.repository.AccountRepository;
import com.digitalmoneyhouse.account.repository.CardRepository;
import com.digitalmoneyhouse.account.repository.TransactionRepository;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);
    private static final int MAX_GENERATION_ATTEMPTS = 10;
    private static final Pattern CVU_OR_CBU = Pattern.compile("\\d{22}");
    private static final Pattern ALIAS = Pattern.compile("[a-z]+\\.[a-z]+\\.[a-z]+");

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final CardRepository cardRepository;
    private final AccountIdentifierGenerator identifierGenerator;
    private final Clock clock;
    private final EntityManager entityManager;

    public AccountService(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            CardRepository cardRepository,
            AccountIdentifierGenerator identifierGenerator,
            Clock clock,
            EntityManager entityManager) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.cardRepository = cardRepository;
        this.identifierGenerator = identifierGenerator;
        this.clock = clock;
        this.entityManager = entityManager;
    }

    @Transactional
    public AccountDetailsResponse openAccount(Long userId, String email) {
        if (userId == null || email == null || email.isBlank()) {
            throw new ValidationException("El usuario y el email son obligatorios");
        }
        if (accountRepository.existsByUserId(userId)) {
            throw new ValidationException("El usuario ya tiene una cuenta");
        }
        Account account = new Account();
        account.setUserId(userId);
        account.setOwnerEmail(email.trim().toLowerCase());
        account.setCvu(uniqueCvu());
        account.setAlias(uniqueAlias());
        account.setBalance(new BigDecimal("0.00"));
        return AccountDetailsResponse.from(accountRepository.save(account));
    }

    @Transactional(readOnly = true)
    public AccountDetailsResponse getById(Long id, String email) {
        return AccountDetailsResponse.from(ownedAccount(id, email));
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> listTransactions(Long id, String email, Integer limit) {
        return listTransactions(id, email, limit, ActivityFilter.none());
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> listTransactions(Long id, String email, Integer limit, ActivityFilter filter) {
        if (limit != null && limit < 1) {
            throw new ValidationException("El límite debe ser mayor a cero");
        }
        var criteria = ActivityCriteria.of(filter, clock);
        Account account = ownedAccount(id, email);
        List<TransactionResponse> transactions = transactionRepository.findByAccountIdOrderByCreatedAtDesc(account.getId())
                .stream()
                .filter(criteria)
                .map(TransactionResponse::from)
                .toList();
        if (limit == null || limit >= transactions.size()) {
            return transactions;
        }
        return transactions.subList(0, limit);
    }

    @Transactional(readOnly = true)
    public List<ActivityResponse> listActivity(Long id, String email) {
        return listActivity(id, email, ActivityFilter.none());
    }

    @Transactional(readOnly = true)
    public List<ActivityResponse> listActivity(Long id, String email, ActivityFilter filter) {
        var criteria = ActivityCriteria.of(filter, clock);
        Account account = ownedAccount(id, email);
        return transactionRepository.findByAccountIdOrderByCreatedAtDesc(account.getId())
                .stream()
                .filter(criteria)
                .map(ActivityResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ActivityResponse getTransference(Long accountId, Long transferenceId, String email) {
        Account account = ownedAccount(accountId, email);
        return transactionRepository.findByIdAndAccountId(transferenceId, account.getId())
                .map(ActivityResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("La transferencia no existe"));
    }

    @Transactional(readOnly = true)
    public byte[] receipt(Long accountId, Long transferenceId, String email) {
        return ReceiptPdf.write(getTransference(accountId, transferenceId, email));
    }

    @Transactional
    public ActivityResponse deposit(Long accountId, String email, DepositRequest request) {
        Account account = ownedAccountForUpdate(accountId, email);
        Card card = cardRepository.findById(request.cardId())
                .orElseThrow(() -> new ResourceNotFoundException("La tarjeta no existe"));
        if (card.getAccountId() == null || !card.getAccountId().equals(account.getId())) {
            throw new InvalidCardException("La tarjeta no está asociada a esta cuenta");
        }
        CardDates.rejectIfExpired(card.getExpirationDate());
        account.setBalance(account.getBalance().add(request.amount()));
        accountRepository.save(account);
        log.info("Ingreso cuenta={} monto={} tarjeta={}", account.getId(), request.amount(), card.getId());

        Transaction transaction = new Transaction();
        transaction.setAccountId(account.getId());
        transaction.setAmount(request.amount());
        transaction.setCreatedAt(Instant.now());
        transaction.setType("INGRESO");
        transaction.setCardId(request.cardId());
        String description = request.description() == null || request.description().isBlank()
                ? "Ingreso desde tarjeta " + card.getType()
                : request.description().trim();
        transaction.setDescription(description);
        return ActivityResponse.from(transactionRepository.save(transaction));
    }

    @Transactional
    public TransferResponse transfer(Long accountId, String email, String destination, TransferRequest request) {
        Long targetId = destinationId(destination);
        if (accountId.equals(targetId)) {
            throw new ValidationException("No podés transferirte a tu misma cuenta");
        }
        // El id del destino no trae el saldo. Si esa consulta dejó la cuenta en memoria,
        // se descarta: la primera entidad que se usa es la del SELECT FOR UPDATE.
        entityManager.clear();
        Account[] locked = lockInIdOrder(accountId, targetId);
        Account origin = locked[0].getId().equals(accountId) ? locked[0] : locked[1];
        Account target = locked[0].getId().equals(targetId) ? locked[0] : locked[1];
        if (!origin.getOwnerEmail().equalsIgnoreCase(email)) {
            throw new ForbiddenException("No tenés permiso para ver esta cuenta");
        }
        if (origin.getBalance().compareTo(request.amount()) < 0) {
            throw new InsufficientFundsException("Fondos insuficientes");
        }
        origin.setBalance(origin.getBalance().subtract(request.amount()));
        target.setBalance(target.getBalance().add(request.amount()));
        accountRepository.save(origin);
        accountRepository.save(target);

        String outgoingDescription = request.description() == null || request.description().isBlank()
                ? "Transferencia a " + target.getAlias()
                : request.description().trim();
        Transaction incoming = movement(target, origin, target, request.amount(), "ENTRANTE", "Transferencia de " + origin.getAlias());
        transactionRepository.save(incoming);
        Transaction outgoing = movement(origin, origin, target, request.amount(), "SALIENTE", outgoingDescription);
        Transaction saved = transactionRepository.save(outgoing);
        log.info("Transferencia origen={} destino={} monto={}", origin.getId(), target.getCvu(), request.amount());
        return TransferResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<RecipientResponse> recentRecipients(Long accountId, String email) {
        Account account = ownedAccount(accountId, email);
        List<RecipientResponse> recipients = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (Transaction transaction : transactionRepository.findByAccountIdAndTypeOrderByCreatedAtDesc(account.getId(), "SALIENTE")) {
            if (transaction.getDestinationCvu() == null || !seen.add(transaction.getDestinationCvu())) {
                continue;
            }
            recipients.add(new RecipientResponse(
                    transaction.getHolder(), transaction.getDestinationCvu(), transaction.getDestinationAlias()));
            if (recipients.size() == 5) {
                break;
            }
        }
        return recipients;
    }

    private Long destinationId(String destination) {
        if (destination == null || destination.isBlank()) {
            throw new ValidationException("El destino es obligatorio");
        }
        String value = destination.trim();
        if (CVU_OR_CBU.matcher(value).matches()) {
            return accountRepository.findIdByCvu(value)
                    .orElseThrow(() -> new ValidationException("La cuenta destino no existe"));
        }
        String alias = value.toLowerCase();
        if (ALIAS.matcher(alias).matches()) {
            return accountRepository.findIdByAlias(alias)
                    .orElseThrow(() -> new ValidationException("La cuenta destino no existe"));
        }
        throw new ValidationException("El destino debe ser un CBU, un CVU o un alias");
    }

    private Transaction movement(
            Account owner, Account origin, Account target, BigDecimal amount, String type, String description) {
        Transaction transaction = new Transaction();
        transaction.setAccountId(owner.getId());
        transaction.setAmount(amount);
        transaction.setCreatedAt(clock.instant());
        transaction.setType(type);
        transaction.setDescription(description);
        transaction.setOriginCvu(origin.getCvu());
        transaction.setOriginAlias(origin.getAlias());
        transaction.setDestinationCvu(target.getCvu());
        transaction.setDestinationAlias(target.getAlias());
        transaction.setHolder(target.getOwnerEmail());
        return transaction;
    }

    @Transactional
    public AccountDetailsResponse updateAlias(Long id, String email, String alias) {
        Account account = ownedAccount(id, email);
        String normalized = alias.trim().toLowerCase();
        if (accountRepository.existsByAliasAndIdNot(normalized, account.getId())) {
            throw new ConflictException("El alias ya está en uso");
        }
        account.setAlias(normalized);
        return AccountDetailsResponse.from(accountRepository.save(account));
    }

    @Transactional
    public void updateOwnerEmail(Long userId, String email) {
        if (userId == null || email == null || email.isBlank()) {
            throw new ValidationException("El usuario y el email son obligatorios");
        }
        Account account = accountRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("La cuenta no existe"));
        account.setOwnerEmail(email.trim().toLowerCase());
        accountRepository.save(account);
    }

    @Transactional(readOnly = true)
    public AccountDetailsResponse findByUserId(Long userId) {
        return accountRepository.findByUserId(userId)
                .map(AccountDetailsResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("La cuenta no existe"));
    }

    private Account ownedAccount(Long id, String email) {
        return requireOwner(accountRepository.findById(id), email);
    }

    private Account ownedAccountForUpdate(Long id, String email) {
        return requireOwner(accountRepository.findByIdForUpdate(id), email);
    }

    private Account requireOwner(java.util.Optional<Account> found, String email) {
        Account account = found.orElseThrow(() -> new ResourceNotFoundException("La cuenta no existe"));
        if (!account.getOwnerEmail().equalsIgnoreCase(email)) {
            throw new ForbiddenException("No tenés permiso para ver esta cuenta");
        }
        return account;
    }

    private Account[] lockInIdOrder(Long originId, Long targetId) {
        Long first = originId < targetId ? originId : targetId;
        Long second = originId < targetId ? targetId : originId;
        Account firstAccount = accountRepository.findByIdForUpdate(first)
                .orElseThrow(() -> missingLockedAccount(first, originId));
        Account secondAccount = accountRepository.findByIdForUpdate(second)
                .orElseThrow(() -> missingLockedAccount(second, originId));
        return new Account[] {firstAccount, secondAccount};
    }

    private RuntimeException missingLockedAccount(Long missingId, Long originId) {
        if (missingId.equals(originId)) {
            return new ResourceNotFoundException("La cuenta no existe");
        }
        return new ValidationException("La cuenta destino no existe");
    }

    private String uniqueCvu() {
        for (int attempt = 0; attempt < MAX_GENERATION_ATTEMPTS; attempt++) {
            String cvu = identifierGenerator.generateCvu();
            if (!accountRepository.existsByCvu(cvu)) {
                return cvu;
            }
        }
        throw new IllegalStateException("No se pudo generar un CVU único");
    }

    private String uniqueAlias() {
        for (int attempt = 0; attempt < MAX_GENERATION_ATTEMPTS; attempt++) {
            String alias = identifierGenerator.generateAlias();
            if (!accountRepository.existsByAlias(alias)) {
                return alias;
            }
        }
        throw new IllegalStateException("No se pudo generar un alias único");
    }
}
