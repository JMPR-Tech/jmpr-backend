package com.jumperguard.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "transacoes_pix")
public class TransacaoPix {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conta_origem_id", nullable = false)
    private Conta contaOrigem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conta_destino_id", nullable = false)
    private Conta contaDestino;

    @Positive(message = "O valor do Pix deve ser positivo.")
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal valor;

    @Column(length = 255)
    private String descricao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusPix status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ClassificacaoRisco classificacaoRisco;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoChavePix tipoChavePix;

    @Column(length = 255)
    private String chavePixMascarada;

    @Column(nullable = false)
    private boolean avisoHorarioProtecao = false;

    @Column(nullable = false, updatable = false)
    private LocalDateTime dataHoraSolicitacao;

    private LocalDateTime dataHoraVerificacao;

    private LocalDateTime dataHoraConfirmacao;

    public TransacaoPix() {}

    @PrePersist
    public void prePersist() {
        if (dataHoraSolicitacao == null) {
            dataHoraSolicitacao = LocalDateTime.now();
        }
    }


    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public Conta getContaOrigem() {
        return contaOrigem;
    }

    public void setContaOrigem(Conta contaOrigem) {
        this.contaOrigem = contaOrigem;
    }

    public Conta getContaDestino() {
        return contaDestino;
    }

    public void setContaDestino(Conta contaDestino) {
        this.contaDestino = contaDestino;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public void setValor(BigDecimal valor) {
        this.valor = valor;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public StatusPix getStatus() {
        return status;
    }

    public void setStatus(StatusPix status) {
        this.status = status;
    }

    public ClassificacaoRisco getClassificacaoRisco() {
        return classificacaoRisco;
    }

    public void setClassificacaoRisco(ClassificacaoRisco classificacaoRisco) {
        this.classificacaoRisco = classificacaoRisco;
    }

    public TipoChavePix getTipoChavePix() {
        return tipoChavePix;
    }

    public void setTipoChavePix(TipoChavePix tipoChavePix) {
        this.tipoChavePix = tipoChavePix;
    }

    public String getChavePixMascarada() {
        return chavePixMascarada;
    }

    public void setChavePixMascarada(String chavePixMascarada) {
        this.chavePixMascarada = chavePixMascarada;
    }

    public boolean isAvisoHorarioProtecao() {
        return avisoHorarioProtecao;
    }

    public void setAvisoHorarioProtecao(boolean avisoHorarioProtecao) {
        this.avisoHorarioProtecao = avisoHorarioProtecao;
    }

    public LocalDateTime getDataHoraSolicitacao() {
        return dataHoraSolicitacao;
    }

    public void setDataHoraSolicitacao(LocalDateTime dataHoraSolicitacao) {
        this.dataHoraSolicitacao = dataHoraSolicitacao;
    }

    public LocalDateTime getDataHoraVerificacao() {
        return dataHoraVerificacao;
    }

    public void setDataHoraVerificacao(LocalDateTime dataHoraVerificacao) {
        this.dataHoraVerificacao = dataHoraVerificacao;
    }

    public LocalDateTime getDataHoraConfirmacao() {
        return dataHoraConfirmacao;
    }

    public void setDataHoraConfirmacao(LocalDateTime dataHoraConfirmacao) {
        this.dataHoraConfirmacao = dataHoraConfirmacao;
    }
}
