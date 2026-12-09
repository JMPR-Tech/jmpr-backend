
package com.jumperguard.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

public record MlResponseDTO(

        String classificacao,

        @JsonProperty("nivel_risco")
        String nivelRisco,

        @JsonProperty("pontuacao_risco")
        BigDecimal pontuacaoRisco,

        String modelo

) {
}
