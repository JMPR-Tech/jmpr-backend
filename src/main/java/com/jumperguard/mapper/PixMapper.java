
package com.jumperguard.mapper;

import com.jumperguard.dto.PixResponseDTO;
import com.jumperguard.model.TransacaoPix;
import org.springframework.stereotype.Component;

@Component
public class PixMapper {

    public PixResponseDTO toResponseDTO(TransacaoPix transacao) {

        return new PixResponseDTO(
                transacao.getId(),
                transacao.getContaOrigem().getId(),
                transacao.getContaDestino().getId(),
                transacao.getContaDestino().getCliente().getNomeCompleto(),
                transacao.getChavePixMascarada(),
                transacao.getValor(),
                transacao.getDescricao(),
                transacao.getStatus(),
                transacao.getClassificacaoRisco(),
                transacao.isAvisoHorarioProtecao(),
                transacao.getDataHoraSolicitacao(),
                transacao.getDataHoraVerificacao(),
                transacao.getDataHoraConfirmacao()
        );
    }
}
