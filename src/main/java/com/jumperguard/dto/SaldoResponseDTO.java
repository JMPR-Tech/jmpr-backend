package com.jumperguard.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record SaldoResponseDTO(UUID contaId, BigDecimal saldoDisponivel) {}
