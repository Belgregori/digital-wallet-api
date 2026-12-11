package com.digitalmoneyhouse.account.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "transactions")
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long accountId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private String description;

    @Column(length = 20)
    private String type;

    private Long cardId;

    @Column(length = 22)
    private String originCvu;

    @Column(length = 255)
    private String originAlias;

    @Column(length = 22)
    private String destinationCvu;

    @Column(length = 255)
    private String destinationAlias;

    @Column(length = 100)
    private String holder;

    public Long getId() {
        return id;
    }

    public Long getAccountId() {
        return accountId;
    }

    public void setAccountId(Long accountId) {
        this.accountId = accountId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Long getCardId() {
        return cardId;
    }

    public void setCardId(Long cardId) {
        this.cardId = cardId;
    }

    public String getOriginCvu() {
        return originCvu;
    }

    public void setOriginCvu(String originCvu) {
        this.originCvu = originCvu;
    }

    public String getOriginAlias() {
        return originAlias;
    }

    public void setOriginAlias(String originAlias) {
        this.originAlias = originAlias;
    }

    public String getDestinationCvu() {
        return destinationCvu;
    }

    public void setDestinationCvu(String destinationCvu) {
        this.destinationCvu = destinationCvu;
    }

    public String getDestinationAlias() {
        return destinationAlias;
    }

    public void setDestinationAlias(String destinationAlias) {
        this.destinationAlias = destinationAlias;
    }

    public String getHolder() {
        return holder;
    }

    public void setHolder(String holder) {
        this.holder = holder;
    }
}
