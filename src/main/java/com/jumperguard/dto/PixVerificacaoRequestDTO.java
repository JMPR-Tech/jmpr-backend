
package com.jumperguard.dto;

import com.jumperguard.model.DecisaoVerificacaoPix;
import jakarta.validation.constraints.NotNull;

public record PixVerificacaoRequestDTO(

        @NotNull(message = "A decisão da verificação é obrigatória")
        DecisaoVerificacaoPix decisao

) {
}
