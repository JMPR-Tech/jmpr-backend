package com.jumperguard.dto;

import java.time.LocalTime;
import java.util.UUID;

public class ConfiguracaoSegurancaResponseDTO {

    private UUID contaId;
    private boolean modoProtecaoAtivo;
    private LocalTime horarioProtecaoInicio;
    private LocalTime horarioProtecaoFim;

    public ConfiguracaoSegurancaResponseDTO(
            UUID contaId,
            boolean modoProtecaoAtivo,
            LocalTime horarioProtecaoInicio,
            LocalTime horarioProtecaoFim
    ) {
        this.contaId = contaId;
        this.modoProtecaoAtivo = modoProtecaoAtivo;
        this.horarioProtecaoInicio = horarioProtecaoInicio;
        this.horarioProtecaoFim = horarioProtecaoFim;
    }

    public UUID getContaId() {
        return contaId;
    }

    public boolean isModoProtecaoAtivo() {
        return modoProtecaoAtivo;
    }

    public LocalTime getHorarioProtecaoInicio() {
        return horarioProtecaoInicio;
    }

    public LocalTime getHorarioProtecaoFim() {
        return horarioProtecaoFim;
    }
}