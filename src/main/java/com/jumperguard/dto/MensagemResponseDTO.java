package com.jumperguard.dto;

import com.jumperguard.model.TipoMensagem;

import java.time.LocalDateTime;
import java.util.UUID;

public record MensagemResponseDTO(
        UUID id,
        TipoMensagem tipo,
        String conteudo,
        LocalDateTime dataHora
) {
}