package com.jumperguard.client;

import com.jumperguard.exception.AssistenteIndisponivelException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.net.http.HttpTimeoutException;
import java.io.InterruptedIOException;
import java.util.List;
import java.util.concurrent.TimeoutException;

@Component
public class GroqModeloLinguagemClient implements ModeloLinguagemClient {

    private static final Logger log = LoggerFactory.getLogger(GroqModeloLinguagemClient.class);
    static final String CHAVE_NAO_CONFIGURADA = "nao-configurada";

    private final ChatClient chatClient;
    private final String apiKey;

    public GroqModeloLinguagemClient(
            ChatClient.Builder builder,
            @Value("classpath:prompts/assistente-sistema.st") Resource promptSistema,
            @Value("${spring.ai.openai.api-key}") String apiKey
    ) {
        this.chatClient = builder.defaultSystem(promptSistema).build();
        this.apiKey = apiKey;
    }

    @Override
    public String responder(List<MensagemHistorico> historico, String novaMensagem) {
        if (apiKey == null || apiKey.isBlank() || CHAVE_NAO_CONFIGURADA.equals(apiKey)) {
            throw new AssistenteIndisponivelException(
                    "Assistente indisponível: a variável de ambiente GROQ_API_KEY não está configurada.", false, null);
        }

        List<Message> contexto = historico.stream()
                .map(m -> m.doCliente()
                        ? (Message) new UserMessage(m.conteudo())
                        : (Message) new AssistantMessage(m.conteudo()))
                .toList();

        String resposta;
        try {
            resposta = chatClient.prompt()
                    .messages(contexto)
                    .user(novaMensagem)
                    .call()
                    .content();
        } catch (RuntimeException ex) {
            boolean tempoEsgotado = foiTimeout(ex);
            log.warn("Falha ao consultar o Groq (timeout={}): {}", tempoEsgotado, ex.getMessage());
            throw new AssistenteIndisponivelException(
                    tempoEsgotado
                            ? "O assistente demorou para responder. Tente novamente em instantes."
                            : "O assistente está indisponível no momento. Tente novamente em instantes.",
                    tempoEsgotado, ex);
        }

        if (resposta == null || resposta.isBlank()) {
            throw new AssistenteIndisponivelException(
                    "O assistente retornou uma resposta vazia. Tente novamente.", false, null);
        }
        return resposta.strip();
    }

    private boolean foiTimeout(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof HttpTimeoutException || t instanceof TimeoutException
                    || t instanceof InterruptedIOException
                    || t.getClass().getSimpleName().toLowerCase().contains("timeout")) {
                return true;
            }
        }
        return false;
    }
}
