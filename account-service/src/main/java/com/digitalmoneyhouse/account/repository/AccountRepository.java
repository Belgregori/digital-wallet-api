package com.digitalmoneyhouse.account.repository;

import com.digitalmoneyhouse.account.entity.Account;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {

    boolean existsByCvu(String cvu);

    boolean existsByAlias(String alias);

    boolean existsByAliasAndIdNot(String alias, Long id);

    boolean existsByUserId(Long userId);

    Optional<Account> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select account from Account account where account.id = :id")
    Optional<Account> findByIdForUpdate(@Param("id") Long id);

    Optional<Account> findByCvu(String cvu);

    Optional<Account> findByAlias(String alias);

    @Query("select account.id from Account account where account.cvu = :cvu")
    Optional<Long> findIdByCvu(@Param("cvu") String cvu);

    @Query("select account.id from Account account where account.alias = :alias")
    Optional<Long> findIdByAlias(@Param("alias") String alias);

    List<Account> findByOwnerEmailIgnoreCase(String ownerEmail);
}
