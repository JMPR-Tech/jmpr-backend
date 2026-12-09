
package com.jumperguard.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

public record MlRequestDTO(

        @JsonProperty("idade_cliente")
        Integer idadeCliente,

        @JsonProperty("tipo_conta")
        String tipoConta,

        @JsonProperty("tipo_transacao")
        String tipoTransacao,

        String modalidade,

        String categoria,

        BigDecimal valor,

        @JsonProperty("saldo_antes")
        BigDecimal saldoAntes,

        @JsonProperty("destino_novo")
        String destinoNovo,

        @JsonProperty("idade_conta_destino_dias")
        BigDecimal idadeContaDestinoDias,

        @JsonProperty("transacoes_24h")
        Integer transacoes24h

) {
}
