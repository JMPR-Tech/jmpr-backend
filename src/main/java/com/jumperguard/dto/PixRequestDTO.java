
package com.jumperguard.dto;

import com.jumperguard.model.TipoChavePix;
import jakarta.validation.constraints.*;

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
        @Digits(
                integer = 17,
                fraction = 2,
                message = "O valor deve ter no máximo 17 dígitos inteiros e 2 casas decimais"
        )
        BigDecimal valor,

        @Size(max = 255, message = "A descrição deve ter no máximo 255 caracteres")
        String descricao

) {
}
