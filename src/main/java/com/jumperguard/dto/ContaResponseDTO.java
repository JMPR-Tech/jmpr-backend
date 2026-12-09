package com.jumperguard.dto;

import com.jumperguard.model.StatusConta;
import com.jumperguard.model.TipoConta;

import java.time.LocalDateTime;
import java.util.UUID;

public record ContaResponseDTO(
        UUID id,
        String numeroConta,
        TipoConta tipo,
        StatusConta status,
        UUID clienteId,
        String nomeCliente,
        LocalDateTime dataCriacao) {}
