package com.jumperguard.dto;

import com.jumperguard.model.NaturezaMovimentacao;
import com.jumperguard.model.TipoMovimentacao;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record MovimentacaoResponseDTO(
        UUID id,
        UUID contaId,
        TipoMovimentacao tipo,
        NaturezaMovimentacao natureza,
        String descricao,
        BigDecimal valor,
        LocalDateTime dataHora,
        UUID transacaoPixId
) {}