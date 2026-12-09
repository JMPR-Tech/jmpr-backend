package com.jumperguard.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record ConversaDetalheResponseDTO(
        UUID id,
        LocalDateTime dataCriacao,
        LocalDateTime dataAtualizacao,
        List<MensagemResponseDTO> mensagens
) {
}