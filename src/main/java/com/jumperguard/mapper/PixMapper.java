
package com.jumperguard.mapper;

import com.jumperguard.dto.PixResponseDTO;
import com.jumperguard.model.TransacaoPix;
import org.springframework.stereotype.Component;

@Component
public class PixMapper {

    public PixResponseDTO toResponseDTO(TransacaoPix transacao) {

        PixResponseDTO dto = new PixResponseDTO();

        dto.setId(transacao.getId());
        dto.setContaOrigemId(transacao.getContaOrigem().getId());
        dto.setContaDestinoId(transacao.getContaDestino().getId());
        dto.setNomeDestinatario(
                transacao.getContaDestino().getCliente().getNomeCompleto()
        );
        dto.setChavePixMascarada(transacao.getChavePixMascarada());
        dto.setValor(transacao.getValor());
        dto.setDescricao(transacao.getDescricao());
        dto.setStatus(transacao.getStatus());
        dto.setClassificacaoRisco(transacao.getClassificacaoRisco());
        dto.setAvisoHorarioProtecao(transacao.isAvisoHorarioProtecao());
        dto.setDataHoraSolicitacao(transacao.getDataHoraSolicitacao());
        dto.setDataHoraVerificacao(transacao.getDataHoraVerificacao());
        dto.setDataHoraConfirmacao(transacao.getDataHoraConfirmacao());

        return dto;
    }
}
