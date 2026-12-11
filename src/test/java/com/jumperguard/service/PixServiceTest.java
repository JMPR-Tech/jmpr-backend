package com.jumperguard.service;

import com.jumperguard.dto.MlRequestDTO;
import com.jumperguard.dto.PixRequestDTO;
import com.jumperguard.dto.PixResponseDTO;
import com.jumperguard.exception.PixEstadoInvalidoException;
import com.jumperguard.exception.SaldoInsuficienteException;
import com.jumperguard.mapper.PixMapper;
import com.jumperguard.model.*;
import com.jumperguard.repository.ClienteRepository;
import com.jumperguard.repository.ContaRepository;
import com.jumperguard.repository.TransacaoPixRepository;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PixServiceTest {

    @Mock
    private TransacaoPixRepository transacaoPixRepository;

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private ContaRepository contaRepository;

    @Mock
    private ContaService contaService;

    @Mock
    private PixMapper pixMapper;

    @Mock
    private ClassificadorRisco classificadorRisco;

    @Mock
    private MovimentacaoService movimentacaoService;

    @InjectMocks
    private PixService pixService;

    private static final String CHAVE_PIX = "destino@teste.com";
    private static final BigDecimal VALOR = new BigDecimal("100.00");

    private Conta contaOrigem;
    private Conta contaDestino;
    private Cliente clienteOrigem;
    private Cliente clienteDestino;

    private UUID contaOrigemId;
    private UUID contaDestinoId;
    private UUID clienteDestinoId;

    private TransacaoPix pix;
    private Conta origem;
    private Conta destino;

    // =========================================================
    // HELPERS - SOLICITAÇÃO
    // =========================================================

    private void prepararSolicitacao(BigDecimal saldo) {
        contaOrigemId = UUID.randomUUID();
        contaDestinoId = UUID.randomUUID();
        clienteDestinoId = UUID.randomUUID();

        contaOrigem = mock(Conta.class);
        contaDestino = mock(Conta.class);
        clienteDestino = mock(Cliente.class);

        when(contaOrigem.getId()).thenReturn(contaOrigemId);
        when(contaOrigem.getStatus()).thenReturn(StatusConta.ATIVA);
        when(contaOrigem.getSaldo()).thenReturn(saldo);

        when(contaDestino.getId()).thenReturn(contaDestinoId);
        when(contaDestino.getStatus()).thenReturn(StatusConta.ATIVA);

        when(clienteDestino.getId()).thenReturn(clienteDestinoId);

        when(contaRepository.findById(contaOrigemId))
                .thenReturn(Optional.of(contaOrigem));

        when(clienteRepository.findByEmail(CHAVE_PIX))
                .thenReturn(Optional.of(clienteDestino));

        when(contaRepository.findByClienteId(clienteDestinoId))
                .thenReturn(Optional.of(contaDestino));
    }

    private void prepararClassificacaoRisco(
            ClassificacaoRisco classificacao
    ) {
        clienteOrigem = mock(Cliente.class);

        when(contaOrigem.getTipo())
                .thenReturn(TipoConta.CORRENTE);

        when(contaOrigem.getCliente())
                .thenReturn(clienteOrigem);

        when(clienteOrigem.getDataNascimento())
                .thenReturn(LocalDate.of(1990, 5, 10));

        when(transacaoPixRepository.existeTransacaoAnterior(
                eq(contaOrigemId),
                eq(contaDestinoId),
                any(LocalDateTime.class)
        )).thenReturn(false);

        when(transacaoPixRepository.contarTransacoesUltimas24Horas(
                eq(contaOrigemId),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        )).thenReturn(0L);

        when(classificadorRisco.classificar(any(MlRequestDTO.class)))
                .thenReturn(classificacao);
    }

    private PixRequestDTO criarRequisicao() {
        return new PixRequestDTO(
                contaOrigemId,
                TipoChavePix.EMAIL,
                CHAVE_PIX,
                VALOR,
                "Pix de teste"
        );
    }

    private void prepararPersistenciaSolicitacao() {
        when(transacaoPixRepository.save(any(TransacaoPix.class)))
                .thenAnswer(invocation -> {
                    TransacaoPix transacao = invocation.getArgument(0);
                    transacao.setId(UUID.randomUUID());
                    transacao.setDataHoraSolicitacao(LocalDateTime.now());
                    return transacao;
                });

        when(pixMapper.toResponseDTO(any(TransacaoPix.class)))
                .thenAnswer(invocation -> criarResposta(
                        invocation.getArgument(0)
                ));
    }

    // =========================================================
    // HELPERS - CONFIRMAÇÃO
    // =========================================================

    private void prepararConfirmacao() {
        origem = new Conta();
        origem.setId(new UUID(0, 2));

        destino = new Conta();
        destino.setId(new UUID(0, 1));

        pix = new TransacaoPix();
        pix.setId(UUID.randomUUID());
        pix.setContaOrigem(origem);
        pix.setContaDestino(destino);
        pix.setValor(new BigDecimal("150.00"));
        pix.setDescricao("Pix de confirmação");
        pix.setClassificacaoRisco(ClassificacaoRisco.BAIXO);
        pix.setTipoChavePix(TipoChavePix.EMAIL);
        pix.setChavePixMascarada("d***@teste.com");
        pix.setDataHoraSolicitacao(LocalDateTime.now());
        pix.setStatus(StatusPix.AGUARDANDO_CONFIRMACAO);

        when(transacaoPixRepository.buscarPorIdComBloqueio(pix.getId()))
                .thenReturn(Optional.of(pix));
    }

    private void prepararBloqueios() {
        when(contaRepository.findByIdForUpdate(origem.getId()))
                .thenReturn(Optional.of(origem));

        when(contaRepository.findByIdForUpdate(destino.getId()))
                .thenReturn(Optional.of(destino));
    }

    // =========================================================
    // HELPERS - RESPOSTA E VALIDAÇÕES
    // =========================================================

    private PixResponseDTO criarResposta(TransacaoPix transacao) {
        return new PixResponseDTO(
                transacao.getId(),
                transacao.getContaOrigem().getId(),
                transacao.getContaDestino().getId(),
                "Cliente destinatário",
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

    private void verificarAusenciaDeOperacoesFinanceiras() {
        verifyNoInteractions(contaService, movimentacaoService);
    }

    // =========================================================
    // TESTES DE SOLICITAÇÃO
    // =========================================================

    @Test
    @DisplayName("Deve solicitar Pix de baixo risco aguardando confirmação")
    void solicitarPix_deveAguardarConfirmacao_quandoRiscoForBaixo() {
        prepararSolicitacao(new BigDecimal("1000.00"));
        prepararClassificacaoRisco(ClassificacaoRisco.BAIXO);
        prepararPersistenciaSolicitacao();

        PixResponseDTO resposta = pixService.solicitarPix(criarRequisicao());

        ArgumentCaptor<TransacaoPix> captor =
                ArgumentCaptor.forClass(TransacaoPix.class);

        verify(transacaoPixRepository).save(captor.capture());

        TransacaoPix transacao = captor.getValue();

        assertThat(transacao.getStatus())
                .isEqualTo(StatusPix.AGUARDANDO_CONFIRMACAO);

        assertThat(transacao.getClassificacaoRisco())
                .isEqualTo(ClassificacaoRisco.BAIXO);

        assertThat(transacao.getValor()).isEqualByComparingTo(VALOR);
        assertThat(transacao.getContaOrigem()).isSameAs(contaOrigem);
        assertThat(transacao.getContaDestino()).isSameAs(contaDestino);
        assertThat(transacao.getDataHoraConfirmacao()).isNull();

        assertThat(resposta.status())
                .isEqualTo(StatusPix.AGUARDANDO_CONFIRMACAO);

        verify(classificadorRisco).classificar(any(MlRequestDTO.class));
        verify(pixMapper).toResponseDTO(transacao);

        verificarAusenciaDeOperacoesFinanceiras();
    }

    @Test
    @DisplayName("Deve solicitar Pix de alto risco aguardando verificação")
    void solicitarPix_deveAguardarVerificacao_quandoRiscoForAlto() {
        prepararSolicitacao(new BigDecimal("1000.00"));
        prepararClassificacaoRisco(ClassificacaoRisco.ALTO);
        prepararPersistenciaSolicitacao();

        PixResponseDTO resposta = pixService.solicitarPix(criarRequisicao());

        ArgumentCaptor<TransacaoPix> captor =
                ArgumentCaptor.forClass(TransacaoPix.class);

        verify(transacaoPixRepository).save(captor.capture());

        TransacaoPix transacao = captor.getValue();

        assertThat(transacao.getStatus())
                .isEqualTo(StatusPix.AGUARDANDO_VERIFICACAO);

        assertThat(transacao.getClassificacaoRisco())
                .isEqualTo(ClassificacaoRisco.ALTO);

        assertThat(transacao.getValor()).isEqualByComparingTo(VALOR);
        assertThat(transacao.getContaOrigem()).isSameAs(contaOrigem);
        assertThat(transacao.getContaDestino()).isSameAs(contaDestino);
        assertThat(transacao.getDataHoraConfirmacao()).isNull();

        assertThat(resposta.status())
                .isEqualTo(StatusPix.AGUARDANDO_VERIFICACAO);

        verify(classificadorRisco).classificar(any(MlRequestDTO.class));
        verify(pixMapper).toResponseDTO(transacao);

        verificarAusenciaDeOperacoesFinanceiras();
    }

    @Test
    @DisplayName("Não deve solicitar Pix quando o saldo for insuficiente")
    void solicitarPix_deveLancarExcecao_quandoSaldoForInsuficiente() {
        prepararSolicitacao(new BigDecimal("50.00"));

        assertThatThrownBy(() -> pixService.solicitarPix(criarRequisicao()))
                .isInstanceOf(SaldoInsuficienteException.class);

        verify(transacaoPixRepository, never())
                .save(any(TransacaoPix.class));

        verifyNoInteractions(classificadorRisco, pixMapper);

        verificarAusenciaDeOperacoesFinanceiras();
    }

    // =========================================================
    // TESTES DE CONFIRMAÇÃO
    // =========================================================

    @Test
    @DisplayName("Deve confirmar Pix com bloqueios ordenados e registro de movimentações")
    void confirmarPix_deveExecutarOperacoesEmOrdemERegistrarMovimentacoes() {
        prepararConfirmacao();
        prepararBloqueios();

        when(transacaoPixRepository.save(pix))
                .thenReturn(pix);

        when(pixMapper.toResponseDTO(pix))
                .thenAnswer(invocation -> criarResposta(
                        invocation.getArgument(0)
                ));

        PixResponseDTO resposta = pixService.confirmarPix(pix.getId());

        InOrder ordem = inOrder(
                transacaoPixRepository,
                contaRepository,
                contaService,
                movimentacaoService,
                pixMapper
        );

        ordem.verify(transacaoPixRepository)
                .buscarPorIdComBloqueio(pix.getId());

        ordem.verify(contaRepository)
                .findByIdForUpdate(destino.getId());

        ordem.verify(contaRepository)
                .findByIdForUpdate(origem.getId());

        ordem.verify(contaService)
                .debitar(origem.getId(), pix.getValor());

        ordem.verify(contaService)
                .creditar(destino.getId(), pix.getValor());

        ordem.verify(transacaoPixRepository)
                .save(pix);

        ordem.verify(movimentacaoService)
                .registrarPix(pix);

        ordem.verify(pixMapper)
                .toResponseDTO(pix);

        assertThat(pix.getStatus())
                .isEqualTo(StatusPix.CONCLUIDA);

        assertThat(pix.getDataHoraConfirmacao())
                .isNotNull();

        assertThat(resposta.status())
                .isEqualTo(StatusPix.CONCLUIDA);

        verify(movimentacaoService, times(1))
                .registrarPix(pix);

        verifyNoMoreInteractions(contaService, movimentacaoService);
    }

    @ParameterizedTest
    @EnumSource(
            value = StatusPix.class,
            names = {"AGUARDANDO_CONFIRMACAO"},
            mode = EnumSource.Mode.EXCLUDE
    )
    @DisplayName("Não deve confirmar Pix em estado inválido")
    void confirmarPix_deveRejeitarEstadoInvalido(StatusPix status) {
        prepararConfirmacao();

        pix.setStatus(status);

        assertThatThrownBy(() -> pixService.confirmarPix(pix.getId()))
                .isInstanceOf(PixEstadoInvalidoException.class);

        assertThat(pix.getStatus()).isEqualTo(status);

        verify(transacaoPixRepository, never())
                .save(any(TransacaoPix.class));

        verifyNoInteractions(
                contaRepository,
                contaService,
                movimentacaoService,
                pixMapper
        );
    }

    @Test
    @DisplayName("Falha no débito não deve concluir Pix nem registrar movimentações")
    void confirmarPix_naoDeveRegistrarMovimentacoes_quandoDebitoFalhar() {
        prepararConfirmacao();
        prepararBloqueios();

        doThrow(new SaldoInsuficienteException("Saldo insuficiente"))
                .when(contaService)
                .debitar(origem.getId(), pix.getValor());

        assertThatThrownBy(() -> pixService.confirmarPix(pix.getId()))
                .isInstanceOf(SaldoInsuficienteException.class);

        verify(contaService)
                .debitar(origem.getId(), pix.getValor());

        verify(contaService, never())
                .creditar(any(UUID.class), any(BigDecimal.class));

        verify(transacaoPixRepository, never())
                .save(any(TransacaoPix.class));

        verifyNoInteractions(movimentacaoService, pixMapper);

        assertThat(pix.getStatus())
                .isEqualTo(StatusPix.AGUARDANDO_CONFIRMACAO);

        assertThat(pix.getDataHoraConfirmacao())
                .isNull();
    }
}