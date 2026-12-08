package com.jumperguard.dto;

import com.jumperguard.model.StatusDeposito;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record DepositoResponseDTO(
        UUID id,
        UUID contaId,
        BigDecimal valor,
        StatusDeposito status,
        LocalDateTime dataHora
) {

}