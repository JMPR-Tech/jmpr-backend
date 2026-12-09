package com.jumperguard.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "movimentacoes",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_movimentacao_pix_tipo",
                        columnNames = {"transacao_pix_id", "tipo"}
                )
        }
)

public class Movimentacao {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conta_id", nullable = false)
    private Conta conta;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transacao_pix_id")
    private TransacaoPix transacaoPix;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoMovimentacao tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private NaturezaMovimentacao natureza;

    @Column(length = 255)
    private String descricao;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false, updatable = false)
    private LocalDateTime dataHora;

    protected Movimentacao() {}

    public Movimentacao(
            Conta conta,
            TipoMovimentacao tipo,
            NaturezaMovimentacao natureza,
            String descricao,
            BigDecimal valor,
            LocalDateTime dataHora
    ) {
        this(
                conta,
                tipo,
                natureza,
                descricao,
                valor,
                dataHora,
                null
        );
    }

    public Movimentacao(
            Conta conta,
            TipoMovimentacao tipo,
            NaturezaMovimentacao natureza,
            String descricao,
            BigDecimal valor,
            LocalDateTime dataHora,
            TransacaoPix transacaoPix
    ) {
        this.conta = conta;
        this.tipo = tipo;
        this.natureza = natureza;
        this.descricao = descricao;
        this.valor = valor;
        this.dataHora = dataHora;
        this.transacaoPix = transacaoPix;
    }

    public UUID getId() {
        return id;
    }

    public Conta getConta() {
        return conta;
    }

    public TransacaoPix getTransacaoPix() {
        return transacaoPix;
    }

    public TipoMovimentacao getTipo() {
        return tipo;
    }

    public NaturezaMovimentacao getNatureza() {
        return natureza;
    }

    public String getDescricao() {
        return descricao;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }
}