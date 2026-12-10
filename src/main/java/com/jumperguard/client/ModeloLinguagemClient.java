package com.jumperguard.client;

import java.util.List;

/**
 * Contrato de comunicação com o modelo de linguagem.
 * Não conhece JPA nem entidades: recebe só textos. Assim o Service
 * não depende do provedor (Groq) e o provedor não depende do banco.
 */
public interface ModeloLinguagemClient {

    String responder(List<MensagemHistorico> historico, String novaMensagem);

    record MensagemHistorico(boolean doCliente, String conteudo) {
    }
}
