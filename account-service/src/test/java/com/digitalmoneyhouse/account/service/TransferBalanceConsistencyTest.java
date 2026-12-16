package com.digitalmoneyhouse.account.service;

import com.digitalmoneyhouse.account.config.TimeConfig;
import com.digitalmoneyhouse.account.dto.TransferRequest;
import com.digitalmoneyhouse.account.entity.Account;
import com.digitalmoneyhouse.account.exception.InsufficientFundsException;
import com.digitalmoneyhouse.account.repository.AccountRepository;
import com.digitalmoneyhouse.account.repository.TransactionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({AccountService.class, TimeConfig.class, AccountIdentifierGenerator.class})
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:accounts;MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=15000",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect"
})
class TransferBalanceConsistencyTest {

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void simultaneousTransfersKeepTheLockedBalance() throws Exception {
        TransactionTemplate transactions = new TransactionTemplate(transactionManager);
        long[] ids = transactions.execute(status -> {
            Account origin = account("ana@example.com", 1L, "1111111111111111111111", "sol.luna.rio", "100.00");
            Account target = account("otro@example.com", 2L, "2222222222222222222222", "rio.mar.sol", "0.00");
            return new long[] {accountRepository.save(origin).getId(), accountRepository.save(target).getId()};
        });
        long originId = ids[0];
        long targetId = ids[1];

        CyclicBarrier start = new CyclicBarrier(2);
        AtomicInteger accepted = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        List<Throwable> failures = new ArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<?>> runs = List.of(
                    pool.submit(() -> transfer(start, accepted, rejected, failures, originId)),
                    pool.submit(() -> transfer(start, accepted, rejected, failures, originId)));
            for (Future<?> run : runs) {
                run.get(20, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertTrue(failures.isEmpty(), () -> failures.toString());
        assertEquals(1, accepted.get());
        assertEquals(1, rejected.get());

        Account origin = accountRepository.findById(originId).orElseThrow();
        Account target = accountRepository.findById(targetId).orElseThrow();
        assertEquals(0, new BigDecimal("20.00").compareTo(origin.getBalance()));
        assertEquals(0, new BigDecimal("80.00").compareTo(target.getBalance()));
        assertEquals(1, transactionRepository.findByAccountIdAndTypeOrderByCreatedAtDesc(originId, "SALIENTE").size());
        assertEquals(1, transactionRepository.findByAccountIdAndTypeOrderByCreatedAtDesc(targetId, "ENTRANTE").size());
    }

    private void transfer(
            CyclicBarrier start,
            AtomicInteger accepted,
            AtomicInteger rejected,
            List<Throwable> failures,
            long originId) {
        try {
            start.await(10, TimeUnit.SECONDS);
            accountService.transfer(originId, "ana@example.com", "rio.mar.sol",
                    new TransferRequest(new BigDecimal("80.00"), "Alquiler"));
            accepted.incrementAndGet();
        } catch (InsufficientFundsException exception) {
            rejected.incrementAndGet();
        } catch (Throwable exception) {
            synchronized (failures) {
                failures.add(exception);
            }
        }
    }

    private Account account(String email, long userId, String cvu, String alias, String balance) {
        Account account = new Account();
        account.setUserId(userId);
        account.setOwnerEmail(email);
        account.setCvu(cvu);
        account.setAlias(alias);
        account.setBalance(new BigDecimal(balance));
        return account;
    }
}
