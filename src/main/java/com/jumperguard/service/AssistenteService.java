package com.jumperguard.service;

import com.jumperguard.client.ModeloLinguagemClient;
import com.jumperguard.client.ModeloLinguagemClient.MensagemHistorico;
import com.jumperguard.dto.ChatRequestDTO;
import com.jumperguard.dto.ChatResponseDTO;
import com.jumperguard.dto.ConversaDetalheResponseDTO;
import com.jumperguard.dto.ConversaResponseDTO;
import com.jumperguard.exception.ClienteNaoEncontradoException;
import com.jumperguard.exception.ConversaNaoEncontradaException;
import com.jumperguard.mapper.AssistenteMapper;
import com.jumperguard.model.Cliente;
import com.jumperguard.model.Conversa;
import com.jumperguard.model.Mensagem;
import com.jumperguard.model.TipoMensagem;
import com.jumperguard.repository.ClienteRepository;
import com.jumperguard.repository.ConversaRepository;
import com.jumperguard.repository.MensagemRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
public class AssistenteService {

    private final ConversaRepository conversaRepository;
    private final ClienteRepository clienteRepository;
    private final MensagemRepository mensagemRepository;
    private final ModeloLinguagemClient modeloLinguagem;
    private final AssistenteMapper assistenteMapper;
    private final TransactionTemplate transactionTemplate;
    private final int maxMensagensContexto;

    public AssistenteService(
            ConversaRepository conversaRepository,
            ClienteRepository clienteRepository,
            MensagemRepository mensagemRepository,
            ModeloLinguagemClient modeloLinguagem,
            AssistenteMapper assistenteMapper,
            TransactionTemplate transactionTemplate,
            @Value("${assistente.contexto.max-mensagens:10}") int maxMensagensContexto
    ) {
        this.conversaRepository = conversaRepository;
        this.clienteRepository = clienteRepository;
        this.mensagemRepository = mensagemRepository;
        this.modeloLinguagem = modeloLinguagem;
        this.assistenteMapper = assistenteMapper;
        this.transactionTemplate = transactionTemplate;
        this.maxMensagensContexto = maxMensagensContexto;
    }

    @Transactional(readOnly = true)
    public List<ConversaResponseDTO> listarConversas(UUID clienteId) {
        garantirClienteExistente(clienteId);
        return conversaRepository.findByClienteIdOrderByDataAtualizacaoDesc(clienteId)
                .stream()
                .map(assistenteMapper::toConversaResponseDTO)
                .toList();
    }

    @Transactional(readOnly = true)
    public ConversaDetalheResponseDTO buscarConversa(UUID id, UUID clienteId) {
        Conversa conversa = buscarConversaDoCliente(id, clienteId);
        List<Mensagem> mensagens = mensagemRepository.findByConversaIdOrderByDataHoraAsc(id);
        return assistenteMapper.toConversaDetalheResponseDTO(conversa, mensagens);
    }

    private Conversa buscarConversaOuFalhar(UUID id) {
        return conversaRepository.findById(id)
                .orElseThrow(() -> new ConversaNaoEncontradaException(id));
    }

    // Conversa de outro cliente responde como inexistente (404), sem revelar que o id existe.
    private Conversa buscarConversaDoCliente(UUID id, UUID clienteId) {
        Conversa conversa = buscarConversaOuFalhar(id);
        if (!conversa.pertenceAo(clienteId)) {
            throw new ConversaNaoEncontradaException(id);
        }
        return conversa;
    }

    private void garantirClienteExistente(UUID clienteId) {
        if (!clienteRepository.existsById(clienteId)) {
            throw new ClienteNaoEncontradoException("Cliente não encontrado.");
        }
    }


    /**
     * Fluxo em 3 passos, sem transação aberta durante a chamada ao Groq:
     * 1) transação curta: busca/cria a conversa, lê o histórico e salva a mensagem do cliente;
     * 2) fora de transação: chama o modelo de linguagem;
     * 3) transação curta: salva a resposta e atualiza a conversa.
     * Se o passo 2 falhar, a mensagem do cliente já está salva e nada é apagado.
     */
    public ChatResponseDTO enviarMensagem(ChatRequestDTO dto) {
        Contexto contexto = transactionTemplate.execute(status -> prepararContexto(dto));

        String resposta = modeloLinguagem.responder(contexto.historico(), dto.mensagem());

        Mensagem respostaSalva = transactionTemplate.execute(status -> salvarResposta(contexto.conversaId(), resposta));
        return assistenteMapper.toChatResponseDTO(respostaSalva);
    }

    private Contexto prepararContexto(ChatRequestDTO dto) {
        Conversa conversa = dto.conversaId() == null
                ? criarConversa(dto.clienteId())
                : buscarConversaDoCliente(dto.conversaId(), dto.clienteId());

        List<MensagemHistorico> historico = carregarHistorico(conversa.getId());

        mensagemRepository.save(new Mensagem(conversa, TipoMensagem.CLIENTE, dto.mensagem().strip()));
        conversa.setDataAtualizacao(LocalDateTime.now());

        return new Contexto(conversa.getId(), historico);
    }

    private Mensagem salvarResposta(UUID conversaId, String resposta) {
        Conversa conversa = buscarConversaOuFalhar(conversaId);
        Mensagem mensagem = mensagemRepository.save(new Mensagem(conversa, TipoMensagem.ASSISTENTE, resposta));
        conversa.setDataAtualizacao(LocalDateTime.now());
        return mensagem;
    }

    private List<MensagemHistorico> carregarHistorico(UUID conversaId) {
        List<Mensagem> ultimas = new ArrayList<>(mensagemRepository.findByConversaIdOrderByDataHoraDesc(
                conversaId, PageRequest.of(0, maxMensagensContexto)));
        Collections.reverse(ultimas);
        return ultimas.stream()
                .map(m -> new MensagemHistorico(m.getTipo() == TipoMensagem.CLIENTE, m.getConteudo()))
                .toList();
    }

    private Conversa criarConversa(UUID clienteId) {
        Cliente cliente = clienteRepository.findById(clienteId)
                .orElseThrow(() -> new ClienteNaoEncontradoException("Cliente não encontrado."));
        Conversa conversa = new Conversa();
        conversa.setCliente(cliente);
        LocalDateTime agora = LocalDateTime.now();
        conversa.setDataCriacao(agora);
        conversa.setDataAtualizacao(agora);
        return conversaRepository.save(conversa);
    }

    private record Contexto(UUID conversaId, List<MensagemHistorico> historico) {
    }

}
