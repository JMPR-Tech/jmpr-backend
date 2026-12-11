package com.jumperguard.service;

import com.jumperguard.client.ModeloLinguagemClient;
import com.jumperguard.client.ModeloLinguagemClient.MensagemHistorico;
import com.jumperguard.dto.ChatRequestDTO;
import com.jumperguard.dto.ChatResponseDTO;
import com.jumperguard.dto.ConversaDetalheResponseDTO;
import com.jumperguard.dto.ConversaResponseDTO;
import com.jumperguard.exception.AssistenteIndisponivelException;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AssistenteServiceTest {

    private static final int MAX_MENSAGENS_CONTEXTO = 10;

    @Mock private ConversaRepository conversaRepository;
    @Mock private ClienteRepository clienteRepository;
    @Mock private MensagemRepository mensagemRepository;
    @Mock private ModeloLinguagemClient modeloLinguagem;
    @Mock private TransactionTemplate transactionTemplate;

    private AssistenteService assistenteService;

    private final UUID conversaId = UUID.randomUUID();
    private final UUID clienteId = UUID.randomUUID();
    private Cliente cliente;
    private Conversa conversa;

    @BeforeEach
    void setUp() {
        // O TransactionTemplate de verdade abriria uma transação; aqui ele só executa o bloco.
        when(transactionTemplate.execute(any())).thenAnswer(inv -> {
            TransactionCallback<?> callback = inv.getArgument(0);
            return callback.doInTransaction(null);
        });

        assistenteService = new AssistenteService(
                conversaRepository,
                clienteRepository,
                mensagemRepository,
                modeloLinguagem,
                new AssistenteMapper(),
                transactionTemplate,
                MAX_MENSAGENS_CONTEXTO
        );

        cliente = new Cliente();
        cliente.setId(clienteId);
        when(clienteRepository.findById(clienteId)).thenReturn(Optional.of(cliente));
        when(clienteRepository.existsById(clienteId)).thenReturn(true);

        conversa = new Conversa();
        conversa.setId(conversaId);
        conversa.setCliente(cliente);
        conversa.setDataCriacao(LocalDateTime.now().minusDays(1));
        conversa.setDataAtualizacao(LocalDateTime.now().minusDays(1));

        when(mensagemRepository.save(any(Mensagem.class))).thenAnswer(inv -> {
            Mensagem m = inv.getArgument(0);
            m.setId(UUID.randomUUID());
            return m;
        });
    }

    private Mensagem mensagem(TipoMensagem tipo, String conteudo, LocalDateTime dataHora) {
        Mensagem m = new Mensagem(conversa, tipo, conteudo);
        m.setId(UUID.randomUUID());
        m.setDataHora(dataHora);
        return m;
    }

    // ===== Conversas =====

    @Test
    @DisplayName("Sem conversaId, cria uma nova conversa e devolve a resposta do assistente")
    void deveCriarNovaConversa() {
        when(conversaRepository.save(any(Conversa.class))).thenAnswer(inv -> {
            Conversa c = inv.getArgument(0);
            c.setId(conversaId);
            return c;
        });
        when(conversaRepository.findById(conversaId)).thenAnswer(inv -> Optional.of(conversa));
        when(mensagemRepository.findByConversaIdOrderByDataHoraDesc(eq(conversaId), any(Pageable.class)))
                .thenReturn(List.of());
        when(modeloLinguagem.responder(anyList(), anyString())).thenReturn("Olá! Como posso ajudar?");

        ChatResponseDTO resposta = assistenteService.enviarMensagem(new ChatRequestDTO(clienteId, null, "Oi"));

        assertEquals(conversaId, resposta.conversaId());
        assertEquals("Olá! Como posso ajudar?", resposta.resposta());
        assertNotNull(resposta.mensagemId());

        ArgumentCaptor<Conversa> captor = ArgumentCaptor.forClass(Conversa.class);
        verify(conversaRepository).save(captor.capture());
        assertNotNull(captor.getValue().getDataCriacao());
        assertNotNull(captor.getValue().getDataAtualizacao());
        assertSame(cliente, captor.getValue().getCliente());
        verify(modeloLinguagem).responder(List.of(), "Oi");
    }

    @Test
    @DisplayName("Com conversaId, continua a conversa existente sem criar outra")
    void deveContinuarConversaExistente() {
        when(conversaRepository.findById(conversaId)).thenReturn(Optional.of(conversa));
        when(mensagemRepository.findByConversaIdOrderByDataHoraDesc(eq(conversaId), any(Pageable.class)))
                .thenReturn(List.of());
        when(modeloLinguagem.responder(anyList(), anyString())).thenReturn("Claro!");

        ChatResponseDTO resposta = assistenteService.enviarMensagem(new ChatRequestDTO(clienteId, conversaId, "Pode explicar?"));

        assertEquals(conversaId, resposta.conversaId());
        verify(conversaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Envia ao modelo o histórico anterior em ordem cronológica")
    void deveEnviarHistoricoEmOrdemCronologica() {
        LocalDateTime base = LocalDateTime.now().minusHours(1);
        Mensagem primeira = mensagem(TipoMensagem.CLIENTE, "O que é Pix?", base);
        Mensagem segunda = mensagem(TipoMensagem.ASSISTENTE, "Pix é uma transferência instantânea.", base.plusMinutes(1));

        when(conversaRepository.findById(conversaId)).thenReturn(Optional.of(conversa));
        // O repositório devolve as mais recentes primeiro; o service precisa inverter.
        when(mensagemRepository.findByConversaIdOrderByDataHoraDesc(eq(conversaId), any(Pageable.class)))
                .thenReturn(List.of(segunda, primeira));
        when(modeloLinguagem.responder(anyList(), anyString())).thenReturn("É seguro, sim.");

        assistenteService.enviarMensagem(new ChatRequestDTO(clienteId, conversaId, "E é seguro?"));

        verify(modeloLinguagem).responder(List.of(
                new MensagemHistorico(true, "O que é Pix?"),
                new MensagemHistorico(false, "Pix é uma transferência instantânea.")
        ), "E é seguro?");
    }

    @Test
    @DisplayName("Limita o contexto enviado ao modelo ao máximo configurado")
    void deveLimitarContextoAoMaximoConfigurado() {
        when(conversaRepository.findById(conversaId)).thenReturn(Optional.of(conversa));
        when(mensagemRepository.findByConversaIdOrderByDataHoraDesc(eq(conversaId), any(Pageable.class)))
                .thenReturn(List.of());
        when(modeloLinguagem.responder(anyList(), anyString())).thenReturn("Ok");

        assistenteService.enviarMensagem(new ChatRequestDTO(clienteId, conversaId, "Oi"));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(mensagemRepository).findByConversaIdOrderByDataHoraDesc(eq(conversaId), captor.capture());
        assertEquals(0, captor.getValue().getPageNumber());
        assertEquals(MAX_MENSAGENS_CONTEXTO, captor.getValue().getPageSize());
    }

    @Test
    @DisplayName("Conversa inexistente: lança exceção e não chama o modelo nem salva mensagens")
    void deveRejeitarConversaInexistenteAoEnviarMensagem() {
        when(conversaRepository.findById(conversaId)).thenReturn(Optional.empty());

        assertThrows(ConversaNaoEncontradaException.class,
                () -> assistenteService.enviarMensagem(new ChatRequestDTO(clienteId, conversaId, "Oi")));

        verifyNoInteractions(modeloLinguagem);
        verify(mensagemRepository, never()).save(any());
    }

    @Test
    @DisplayName("Lista as conversas na ordem devolvida pelo repositório (mais recente primeiro)")
    void deveListarConversas() {
        Conversa outra = new Conversa();
        outra.setId(UUID.randomUUID());
        outra.setDataCriacao(LocalDateTime.now());
        outra.setDataAtualizacao(LocalDateTime.now());
        when(conversaRepository.findByClienteIdOrderByDataAtualizacaoDesc(clienteId)).thenReturn(List.of(outra, conversa));

        List<ConversaResponseDTO> conversas = assistenteService.listarConversas(clienteId);

        assertEquals(2, conversas.size());
        assertEquals(outra.getId(), conversas.get(0).id());
        assertEquals(conversaId, conversas.get(1).id());
    }

    @Test
    @DisplayName("Consulta uma conversa existente com as mensagens e seus tipos")
    void deveBuscarConversaExistente() {
        LocalDateTime base = LocalDateTime.now().minusMinutes(5);
        when(conversaRepository.findById(conversaId)).thenReturn(Optional.of(conversa));
        when(mensagemRepository.findByConversaIdOrderByDataHoraAsc(conversaId)).thenReturn(List.of(
                mensagem(TipoMensagem.CLIENTE, "Oi", base),
                mensagem(TipoMensagem.ASSISTENTE, "Olá!", base.plusSeconds(2))
        ));

        ConversaDetalheResponseDTO detalhe = assistenteService.buscarConversa(conversaId, clienteId);

        assertEquals(conversaId, detalhe.id());
        assertEquals(2, detalhe.mensagens().size());
        assertEquals(TipoMensagem.CLIENTE, detalhe.mensagens().get(0).tipo());
        assertEquals(TipoMensagem.ASSISTENTE, detalhe.mensagens().get(1).tipo());
    }

    @Test
    @DisplayName("Consulta de conversa inexistente lança ConversaNaoEncontradaException")
    void deveRejeitarConsultaDeConversaInexistente() {
        when(conversaRepository.findById(conversaId)).thenReturn(Optional.empty());

        assertThrows(ConversaNaoEncontradaException.class, () -> assistenteService.buscarConversa(conversaId, clienteId));
    }

    // ===== Conversas por cliente =====

    @Test
    @DisplayName("Continuar a conversa de outro cliente: responde como inexistente e não chama o modelo")
    void deveRejeitarMensagemEmConversaDeOutroCliente() {
        when(conversaRepository.findById(conversaId)).thenReturn(Optional.of(conversa));

        assertThrows(ConversaNaoEncontradaException.class,
                () -> assistenteService.enviarMensagem(new ChatRequestDTO(UUID.randomUUID(), conversaId, "Oi")));

        verifyNoInteractions(modeloLinguagem);
        verify(mensagemRepository, never()).save(any());
    }

    @Test
    @DisplayName("Consultar a conversa de outro cliente: responde como inexistente")
    void deveRejeitarConsultaDeConversaDeOutroCliente() {
        when(conversaRepository.findById(conversaId)).thenReturn(Optional.of(conversa));

        assertThrows(ConversaNaoEncontradaException.class,
                () -> assistenteService.buscarConversa(conversaId, UUID.randomUUID()));

        verify(mensagemRepository, never()).findByConversaIdOrderByDataHoraAsc(any());
    }

    @Test
    @DisplayName("Conversa antiga, sem cliente vinculado: ninguém consegue consultar")
    void deveRejeitarConversaSemCliente() {
        conversa.setCliente(null);
        when(conversaRepository.findById(conversaId)).thenReturn(Optional.of(conversa));

        assertThrows(ConversaNaoEncontradaException.class,
                () -> assistenteService.buscarConversa(conversaId, clienteId));
    }

    @Test
    @DisplayName("Nova conversa para cliente inexistente: 404 e nada é criado")
    void deveRejeitarNovaConversaDeClienteInexistente() {
        UUID inexistente = UUID.randomUUID();
        when(clienteRepository.findById(inexistente)).thenReturn(Optional.empty());

        assertThrows(ClienteNaoEncontradoException.class,
                () -> assistenteService.enviarMensagem(new ChatRequestDTO(inexistente, null, "Oi")));

        verify(conversaRepository, never()).save(any());
        verifyNoInteractions(modeloLinguagem);
    }

    @Test
    @DisplayName("Listar conversas de cliente inexistente: 404")
    void deveRejeitarListagemDeClienteInexistente() {
        UUID inexistente = UUID.randomUUID();
        when(clienteRepository.existsById(inexistente)).thenReturn(false);

        assertThrows(ClienteNaoEncontradoException.class,
                () -> assistenteService.listarConversas(inexistente));

        verify(conversaRepository, never()).findByClienteIdOrderByDataAtualizacaoDesc(any());
    }

    // ===== Mensagens =====

    @Test
    @DisplayName("Salva a mensagem do cliente (sem espaços nas pontas) e depois a resposta do assistente")
    void deveSalvarMensagemDoClienteEResposta() {
        when(conversaRepository.findById(conversaId)).thenReturn(Optional.of(conversa));
        when(mensagemRepository.findByConversaIdOrderByDataHoraDesc(eq(conversaId), any(Pageable.class)))
                .thenReturn(List.of());
        when(modeloLinguagem.responder(anyList(), anyString())).thenReturn("  Resposta do Jumper  ");

        assistenteService.enviarMensagem(new ChatRequestDTO(clienteId, conversaId, "  Como faço um Pix?  "));

        ArgumentCaptor<Mensagem> captor = ArgumentCaptor.forClass(Mensagem.class);
        verify(mensagemRepository, times(2)).save(captor.capture());
        Mensagem doCliente = captor.getAllValues().get(0);
        Mensagem doAssistente = captor.getAllValues().get(1);

        assertEquals(TipoMensagem.CLIENTE, doCliente.getTipo());
        assertEquals("Como faço um Pix?", doCliente.getConteudo());
        assertSame(conversa, doCliente.getConversa());

        assertEquals(TipoMensagem.ASSISTENTE, doAssistente.getTipo());
        assertSame(conversa, doAssistente.getConversa());
        assertNotNull(doAssistente.getDataHora());
    }

    @Test
    @DisplayName("Atualiza a data de atualização da conversa ao receber mensagem")
    void deveAtualizarDataDaConversa() {
        LocalDateTime antes = conversa.getDataAtualizacao();
        when(conversaRepository.findById(conversaId)).thenReturn(Optional.of(conversa));
        when(mensagemRepository.findByConversaIdOrderByDataHoraDesc(eq(conversaId), any(Pageable.class)))
                .thenReturn(List.of());
        when(modeloLinguagem.responder(anyList(), anyString())).thenReturn("Ok");

        assistenteService.enviarMensagem(new ChatRequestDTO(clienteId, conversaId, "Oi"));

        assertTrue(conversa.getDataAtualizacao().isAfter(antes));
    }

    // ===== Falhas do provedor =====

    @Test
    @DisplayName("Falha no Groq: a mensagem do cliente continua salva e nenhuma resposta é gravada")
    void naoDeveGravarRespostaQuandoGroqFalhar() {
        when(conversaRepository.findById(conversaId)).thenReturn(Optional.of(conversa));
        when(mensagemRepository.findByConversaIdOrderByDataHoraDesc(eq(conversaId), any(Pageable.class)))
                .thenReturn(List.of());
        when(modeloLinguagem.responder(anyList(), anyString()))
                .thenThrow(new AssistenteIndisponivelException("indisponível", false, null));

        assertThrows(AssistenteIndisponivelException.class,
                () -> assistenteService.enviarMensagem(new ChatRequestDTO(clienteId, conversaId, "Oi")));

        ArgumentCaptor<Mensagem> captor = ArgumentCaptor.forClass(Mensagem.class);
        verify(mensagemRepository, times(1)).save(captor.capture());
        assertEquals(TipoMensagem.CLIENTE, captor.getValue().getTipo());
        verify(mensagemRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Timeout no Groq: a exceção chega ao controller marcada como tempo esgotado")
    void devePropagarTimeoutDoGroq() {
        when(conversaRepository.findById(conversaId)).thenReturn(Optional.of(conversa));
        when(mensagemRepository.findByConversaIdOrderByDataHoraDesc(eq(conversaId), any(Pageable.class)))
                .thenReturn(List.of());
        when(modeloLinguagem.responder(anyList(), anyString()))
                .thenThrow(new AssistenteIndisponivelException("demorou", true, null));

        AssistenteIndisponivelException ex = assertThrows(AssistenteIndisponivelException.class,
                () -> assistenteService.enviarMensagem(new ChatRequestDTO(clienteId, conversaId, "Oi")));

        assertTrue(ex.isTempoEsgotado());
    }

    @Test
    @DisplayName("Falha ao salvar a mensagem do cliente: o modelo não é chamado")
    void naoDeveChamarModeloQuandoPersistenciaFalhar() {
        when(conversaRepository.findById(conversaId)).thenReturn(Optional.of(conversa));
        when(mensagemRepository.findByConversaIdOrderByDataHoraDesc(eq(conversaId), any(Pageable.class)))
                .thenReturn(List.of());
        when(mensagemRepository.save(any(Mensagem.class)))
                .thenThrow(new DataAccessResourceFailureException("banco fora do ar"));

        assertThrows(DataAccessResourceFailureException.class,
                () -> assistenteService.enviarMensagem(new ChatRequestDTO(clienteId, conversaId, "Oi")));

        verifyNoInteractions(modeloLinguagem);
    }

    @Test
    @DisplayName("Abre uma transação curta antes e outra depois da chamada ao modelo")
    void naoDeveManterTransacaoAbertaDuranteChamadaAoModelo() {
        when(conversaRepository.findById(conversaId)).thenReturn(Optional.of(conversa));
        when(mensagemRepository.findByConversaIdOrderByDataHoraDesc(eq(conversaId), any(Pageable.class)))
                .thenReturn(List.of());
        when(modeloLinguagem.responder(anyList(), anyString())).thenReturn("Ok");

        assistenteService.enviarMensagem(new ChatRequestDTO(clienteId, conversaId, "Oi"));

        var ordem = inOrder(transactionTemplate, modeloLinguagem);
        ordem.verify(transactionTemplate).execute(any());
        ordem.verify(modeloLinguagem).responder(anyList(), anyString());
        ordem.verify(transactionTemplate).execute(any());
    }
}
