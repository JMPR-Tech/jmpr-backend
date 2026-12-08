
package com.jumperguard.dto;

import com.jumperguard.model.ClassificacaoRisco;
import com.jumperguard.model.StatusPix;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public class PixResponseDTO {

    private UUID id;
    private UUID contaOrigemId;
    private UUID contaDestinoId;
    private String nomeDestinatario;
    private String chavePixMascarada;
    private BigDecimal valor;
    private String descricao;
    private StatusPix status;
    private ClassificacaoRisco classificacaoRisco;
    private boolean avisoHorarioProtecao;
    private LocalDateTime dataHoraSolicitacao;
    private LocalDateTime dataHoraVerificacao;
    private LocalDateTime dataHoraConfirmacao;

    // Getters e Setters

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getContaOrigemId() {
        return contaOrigemId;
    }

    public void setContaOrigemId(UUID contaOrigemId) {
        this.contaOrigemId = contaOrigemId;
    }

    public UUID getContaDestinoId() {
        return contaDestinoId;
    }

    public void setContaDestinoId(UUID contaDestinoId) {
        this.contaDestinoId = contaDestinoId;
    }

    public String getNomeDestinatario() {
        return nomeDestinatario;
    }

    public void setNomeDestinatario(String nomeDestinatario) {
        this.nomeDestinatario = nomeDestinatario;
    }

    public String getChavePixMascarada() {
        return chavePixMascarada;
    }

    public void setChavePixMascarada(String chavePixMascarada) {
        this.chavePixMascarada = chavePixMascarada;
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
