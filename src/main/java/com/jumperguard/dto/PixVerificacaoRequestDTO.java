
package com.jumperguard.dto;

import com.jumperguard.model.DecisaoVerificacaoPix;
import jakarta.validation.constraints.NotNull;

public class PixVerificacaoRequestDTO {

    @NotNull(message = "A decisão da verificação é obrigatória")
    private DecisaoVerificacaoPix decisao;

    public DecisaoVerificacaoPix getDecisao() {
        return decisao;
    }

    public void setDecisao(DecisaoVerificacaoPix decisao) {
        this.decisao = decisao;
    }
}
