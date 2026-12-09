package com.jumperguard.dto;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

    public record DepositoRequestDTO(
            @NotNull(message = "A conta é obrigatória")
            UUID contaId,

            @NotNull(message = "O valor é obrigatório")
            @DecimalMin(value = "0.00", inclusive = false, message = "O valor deve ser maior que zero")
            BigDecimal valor
    ) {

    }

