
package com.jumperguard.dto;

import com.jumperguard.model.TipoChavePix;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record PixRequestDTO(

        @NotNull(message = "A conta de origem é obrigatória")
        UUID contaOrigemId,

        @NotNull(message = "O tipo da chave Pix é obrigatório")
        TipoChavePix tipoChavePix,

        @NotBlank(message = "A chave Pix é obrigatória")
        String chavePix,

        @NotNull(message = "O valor é obrigatório")
        @DecimalMin(value = "0.01", message = "O valor deve ser maior que zero")
        BigDecimal valor,

        @Size(max = 255, message = "A descrição deve ter no máximo 255 caracteres")
        String descricao

) {
}
