package com.jumperguard.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(
        name = "contas",
        check = @CheckConstraint(
                name = "ck_contas_saldo_nao_negativo",
                constraint = "saldo >= 0"
        )
)
public class Conta {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String numeroConta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoConta tipo = TipoConta.CORRENTE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusConta status = StatusConta.ATIVA;

    @PositiveOrZero(message = "O saldo não pode ser negativo.")
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal saldo = BigDecimal.ZERO;

    @OneToOne(optional = false)
    @JoinColumn(name = "cliente_id", nullable = false, unique = true)
    private Cliente cliente;

    @Column(nullable = false, updatable = false)
    private LocalDateTime dataCriacao;

    @Column(nullable = false)
    private boolean modoProtecaoAtivo = false;

    private LocalTime horarioProtecaoInicio;

    private LocalTime horarioProtecaoFim;

    public Conta() {}

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getNumeroConta() {
        return numeroConta;
    }

    public void setNumeroConta(String numeroConta) {
        this.numeroConta = numeroConta;
    }

    public TipoConta getTipo() {
        return tipo;
    }

    public void setTipo(TipoConta tipo) {
        this.tipo = tipo;
    }

    public StatusConta getStatus() {
        return status;
    }

    public void setStatus(StatusConta status) {
        this.status = status;
    }

    public BigDecimal getSaldo() {
        return saldo;
    }

    public void setSaldo(BigDecimal saldo) {
        if (saldo == null) {
            throw new IllegalArgumentException("O saldo não pode ser nulo.");
        }

        if (saldo.signum() < 0) {
            throw new IllegalArgumentException("O saldo não pode ser negativo.");
        }

        this.saldo = saldo;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public void setCliente(Cliente cliente) {
        this.cliente = cliente;
    }

    public LocalDateTime getDataCriacao() {
        return dataCriacao;
    }

    public void setDataCriacao(LocalDateTime dataCriacao) {
        this.dataCriacao = dataCriacao;
    }

    public boolean isModoProtecaoAtivo() {
        return modoProtecaoAtivo;
    }

    public void setModoProtecaoAtivo(boolean modoProtecaoAtivo) {
        this.modoProtecaoAtivo = modoProtecaoAtivo;
    }

    public LocalTime getHorarioProtecaoInicio() {
        return horarioProtecaoInicio;
    }

    public void setHorarioProtecaoInicio(LocalTime horarioProtecaoInicio) {
        this.horarioProtecaoInicio = horarioProtecaoInicio;
    }

    public LocalTime getHorarioProtecaoFim() {
        return horarioProtecaoFim;
    }

    public void setHorarioProtecaoFim(LocalTime horarioProtecaoFim) {
        this.horarioProtecaoFim = horarioProtecaoFim;
    }

    @PrePersist
    protected void prePersist() {
        if (dataCriacao == null) {
            dataCriacao = LocalDateTime.now();
        }
    }
}