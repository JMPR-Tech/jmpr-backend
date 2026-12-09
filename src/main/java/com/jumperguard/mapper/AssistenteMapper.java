package com.jumperguard.mapper;

import com.jumperguard.dto.ChatResponseDTO;
import com.jumperguard.dto.ConversaDetalheResponseDTO;
import com.jumperguard.dto.ConversaResponseDTO;
import com.jumperguard.dto.MensagemResponseDTO;
import com.jumperguard.model.Conversa;
import com.jumperguard.model.Mensagem;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AssistenteMapper {

    public ChatResponseDTO toChatResponseDTO(Mensagem respostaAssistente) {
        return new ChatResponseDTO(
                respostaAssistente.getConversa().getId(),
                respostaAssistente.getId(),
                respostaAssistente.getConteudo(),
                respostaAssistente.getDataHora()
        );
    }

    public MensagemResponseDTO toMensagemResponseDTO(Mensagem mensagem) {
        return new MensagemResponseDTO(
                mensagem.getId(),
                mensagem.getTipo(),
                mensagem.getConteudo(),
                mensagem.getDataHora()
        );
    }

    public ConversaResponseDTO toConversaResponseDTO(Conversa conversa) {
        return new ConversaResponseDTO(
                conversa.getId(),
                conversa.getDataCriacao(),
                conversa.getDataAtualizacao()
        );
    }

    public ConversaDetalheResponseDTO toConversaDetalheResponseDTO(Conversa conversa, List<Mensagem> mensagens) {
        return new ConversaDetalheResponseDTO(
                conversa.getId(),
                conversa.getDataCriacao(),
                conversa.getDataAtualizacao(),
                mensagens.stream().map(this::toMensagemResponseDTO).toList()
        );
    }
}