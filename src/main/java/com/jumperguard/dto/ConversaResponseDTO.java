package com.jumperguard.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record ConversaResponseDTO(
        UUID id,
        LocalDateTime dataCriacao,
        LocalDateTime dataAtualizacao
) {
}