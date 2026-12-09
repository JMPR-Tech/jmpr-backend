
package com.jumperguard.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

public record ConfiguracaoSegurancaRequestDTO(

        @NotNull(message = "Informe se o modo de proteção está ativo.")
        Boolean modoProtecaoAtivo,

        LocalTime horarioProtecaoInicio,

        LocalTime horarioProtecaoFim

) {

    @AssertTrue(message = "Informe horários de início e fim diferentes quando a proteção estiver ativa.")
    public boolean isHorarioValido() {

        if (Boolean.TRUE.equals(modoProtecaoAtivo)) {
            return horarioProtecaoInicio != null
                    && horarioProtecaoFim != null
                    && !horarioProtecaoInicio.equals(horarioProtecaoFim);
        }

        return true;
    }
}
