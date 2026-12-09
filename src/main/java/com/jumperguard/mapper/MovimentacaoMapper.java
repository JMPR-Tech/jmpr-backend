package com.jumperguard.mapper;

import com.jumperguard.dto.MovimentacaoResponseDTO;
import com.jumperguard.model.Movimentacao;
import org.springframework.stereotype.Component;

@Component
public class MovimentacaoMapper {
    public MovimentacaoResponseDTO toResponse(Movimentacao movimentacao) {
        return new MovimentacaoResponseDTO(
                movimentacao.getId(),
                movimentacao.getConta().getId(),
                movimentacao.getTipo(),
                movimentacao.getNatureza(),
                movimentacao.getDescricao(),
                movimentacao.getValor(),
                movimentacao.getDataHora(),
                movimentacao.getTransacaoPix() != null
                        ? movimentacao.getTransacaoPix().getId()
                        : null
        );
    }
}