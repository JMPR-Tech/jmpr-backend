package com.jumperguard.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record ChatResponseDTO(
        UUID conversaId,
        UUID mensagemId,
        String resposta,
        LocalDateTime dataHora
) {
}