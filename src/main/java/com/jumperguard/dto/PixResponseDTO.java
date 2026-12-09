package com.jumperguard.dto;

import com.jumperguard.model.ClassificacaoRisco;
import com.jumperguard.model.StatusPix;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record PixResponseDTO(

        UUID id,
        UUID contaOrigemId,
        UUID contaDestinoId,
        String nomeDestinatario,
        String chavePixMascarada,
        BigDecimal valor,
        String descricao,
        StatusPix status,
        ClassificacaoRisco classificacaoRisco,
        boolean avisoHorarioProtecao,
        LocalDateTime dataHoraSolicitacao,
        LocalDateTime dataHoraVerificacao,
        LocalDateTime dataHoraConfirmacao

) {
}
