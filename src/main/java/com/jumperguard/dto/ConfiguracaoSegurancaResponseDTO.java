
package com.jumperguard.dto;

import java.time.LocalTime;
import java.util.UUID;

public record ConfiguracaoSegurancaResponseDTO(

        UUID contaId,
        boolean modoProtecaoAtivo,
        LocalTime horarioProtecaoInicio,
        LocalTime horarioProtecaoFim

) {
}
