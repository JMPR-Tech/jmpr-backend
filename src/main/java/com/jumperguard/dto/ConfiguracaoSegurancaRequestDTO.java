package com.jumperguard.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

public class ConfiguracaoSegurancaRequestDTO {

    @NotNull(message = "Informe se o modo de proteção está ativo.")
    private Boolean modoProtecaoAtivo;

    private LocalTime horarioProtecaoInicio;

    private LocalTime horarioProtecaoFim;

    @AssertTrue(message = "Informe o horário de início e fim quando a proteção estiver ativa.")
    public boolean isHorarioValido() {
        if (Boolean.TRUE.equals(modoProtecaoAtivo)) {
            return horarioProtecaoInicio != null
                    && horarioProtecaoFim != null
                    && !horarioProtecaoInicio.equals(horarioProtecaoFim);
        }

        return true;
    }

    public Boolean getModoProtecaoAtivo() {
        return modoProtecaoAtivo;
    }

    public void setModoProtecaoAtivo(Boolean modoProtecaoAtivo) {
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
}