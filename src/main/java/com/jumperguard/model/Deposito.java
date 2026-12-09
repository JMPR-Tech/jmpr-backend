package com.jumperguard.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "depositos")
public class Deposito {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conta_id", nullable = false)
    private Conta conta;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal valor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusDeposito status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime dataHora;

    protected Deposito() {}

    public Deposito(Conta conta, BigDecimal valor) {
        this.conta = conta;
        this.valor = valor;
        this.status = StatusDeposito.CONCLUIDO;
        this.dataHora = LocalDateTime.now();
    }

    public UUID getId() { return id; }
    public Conta getConta() { return conta; }
    public BigDecimal getValor() { return valor; }
    public StatusDeposito getStatus() { return status; }
    public LocalDateTime getDataHora() { return dataHora; }
}