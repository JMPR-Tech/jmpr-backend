package com.jumperguard.service;

import com.jumperguard.dto.MovimentacaoResponseDTO;
import com.jumperguard.exception.ContaNaoEncontradaException;
import com.jumperguard.exception.MovimentacaoNaoEncontradaException;
import com.jumperguard.exception.PeriodoConsultaInvalidoException;
import com.jumperguard.exception.ValorMovimentacaoInvalidoException;
import com.jumperguard.mapper.MovimentacaoMapper;
import com.jumperguard.model.Conta;
import com.jumperguard.model.StatusPix;
import com.jumperguard.model.TransacaoPix;
import com.jumperguard.model.Movimentacao;
import com.jumperguard.model.NaturezaMovimentacao;
import com.jumperguard.model.TipoMovimentacao;
import com.jumperguard.repository.ContaRepository;
import com.jumperguard.repository.MovimentacaoRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MovimentacaoServiceTest {
    @Mock
    private MovimentacaoRepository movimentacaoRepository;

    @Mock
    private ContaRepository contaRepository;

    @Mock
    private MovimentacaoMapper movimentacaoMapper;

    @InjectMocks
    private MovimentacaoService movimentacaoService;

    private UUID contaId;
    private UUID movimentacaoId;
    private Conta conta;
    private LocalDateTime dataHora;
    private Movimentacao movimentacao;
    private MovimentacaoResponseDTO resposta;

    @BeforeEach
    void configurar() {
        contaId = UUID.randomUUID();
        movimentacaoId = UUID.randomUUID();

        conta = new Conta();
        conta.setId(contaId);

        dataHora = LocalDateTime.of(2026, 12, 5, 10, 30);

        movimentacao = new Movimentacao(
                conta,
                TipoMovimentacao.DEPOSITO,
                NaturezaMovimentacao.ENTRADA,
                "Depósito de teste",
                new BigDecimal("100.00"),
                dataHora
        );

        resposta = new MovimentacaoResponseDTO(
                movimentacaoId,
                contaId,
                TipoMovimentacao.DEPOSITO,
                NaturezaMovimentacao.ENTRADA,
                "Depósito de teste",
                new BigDecimal("100.00"),
                dataHora,
                null
        );
    }

    @Test
    void deveListarMovimentacoesDaConta() {
        when(contaRepository.existsById(contaId))
                .thenReturn(true);
        when(movimentacaoRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(movimentacao));
        when(movimentacaoMapper.toResponse(movimentacao))
                .thenReturn(resposta);

        List<MovimentacaoResponseDTO> resultado = movimentacaoService.listar(contaId, null, null, null);

        assertEquals(1, resultado.size());
        assertEquals(resposta, resultado.get(0));
        assertEquals(contaId, resultado.get(0).contaId());

        verify(contaRepository).existsById(contaId);
        verify(movimentacaoMapper).toResponse(movimentacao);
        verify(movimentacaoRepository, never()).save(any(Movimentacao.class));
    }

    @Test
    void deveRetornarListaVaziaQuandoNaoExistiremMovimentacoes() {
        when(contaRepository.existsById(contaId))
                .thenReturn(true);
        when(movimentacaoRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of());

        List<MovimentacaoResponseDTO> resultado = movimentacaoService.listar(contaId, null, null, null);

        assertTrue(resultado.isEmpty());
        verifyNoInteractions(movimentacaoMapper);
    }

    @Test
    void deveRejeitarConsultaDeContaInexistente() {
        when(contaRepository.existsById(contaId))
                .thenReturn(false);

        assertThrows(ContaNaoEncontradaException.class,
                () -> movimentacaoService.listar(contaId, null, null, null));

        verifyNoInteractions(movimentacaoRepository, movimentacaoMapper);
    }

    @Test
    void deveRejeitarConsultaSemIdentificadorDaConta() {
        assertThrows(ValorMovimentacaoInvalidoException.class,
                () -> movimentacaoService.listar(null, null, null, null));

        verifyNoInteractions(contaRepository, movimentacaoRepository, movimentacaoMapper);
    }

    @Test
    void deveBuscarMovimentacaoExistente() {
        when(contaRepository.existsById(contaId))
                .thenReturn(true);
        when(movimentacaoRepository.findByIdAndContaId(movimentacaoId, contaId))
                .thenReturn(Optional.of(movimentacao));
        when(movimentacaoMapper.toResponse(movimentacao))
                .thenReturn(resposta);

        MovimentacaoResponseDTO resultado = movimentacaoService.buscarPorId(movimentacaoId, contaId);

        assertEquals(resposta, resultado);
        verify(movimentacaoRepository).findByIdAndContaId(movimentacaoId, contaId);
    }

    @Test
    void deveRejeitarMovimentacaoInexistente() {
        when(contaRepository.existsById(contaId))
                .thenReturn(true);
        when(movimentacaoRepository.findByIdAndContaId(movimentacaoId, contaId))
                .thenReturn(Optional.empty());

        assertThrows(MovimentacaoNaoEncontradaException.class,
                () -> movimentacaoService.buscarPorId(movimentacaoId, contaId));

        verifyNoInteractions(movimentacaoMapper);
    }

    @Test
    void deveRestringirConsultaIndividualAContaInformada() {
        UUID outraContaId = UUID.randomUUID();

        when(contaRepository.existsById(outraContaId))
                .thenReturn(true);
        when(movimentacaoRepository.findByIdAndContaId(movimentacaoId, outraContaId))
                .thenReturn(Optional.empty());

        assertThrows(MovimentacaoNaoEncontradaException.class,
                () -> movimentacaoService.buscarPorId(movimentacaoId, outraContaId));

        verify(movimentacaoRepository).findByIdAndContaId(movimentacaoId, outraContaId);
        verifyNoInteractions(movimentacaoMapper);
    }

    @ParameterizedTest
    @EnumSource(TipoMovimentacao.class)
    void deveEncaminharConsultaComFiltroPorTipo(TipoMovimentacao tipo) {
        when(contaRepository.existsById(contaId))
                .thenReturn(true);
        when(movimentacaoRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of());

        movimentacaoService.listar(contaId, tipo, null, null);

        verify(movimentacaoRepository).findAll(any(Specification.class), any(Sort.class));
    }

    @Test
    void deveEncaminharConsultaComFiltroPorPeriodo() {
        when(contaRepository.existsById(contaId))
                .thenReturn(true);
        when(movimentacaoRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of());

        movimentacaoService.listar(
                contaId,
                null,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 8)
        );

        verify(movimentacaoRepository).findAll(any(Specification.class), any(Sort.class));
    }

    @Test
    void deveEncaminharConsultaComFiltrosCombinados() {
        when(contaRepository.existsById(contaId))
                .thenReturn(true);
        when(movimentacaoRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of());

        movimentacaoService.listar(
                contaId,
                TipoMovimentacao.DEPOSITO,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 8)
        );

        verify(movimentacaoRepository).findAll(any(Specification.class), any(Sort.class));
    }

    @Test
    void deveRejeitarPeriodoInvertido() {
        when(contaRepository.existsById(contaId))
                .thenReturn(true);

        assertThrows(PeriodoConsultaInvalidoException.class,
                () -> movimentacaoService.listar(
                        contaId,
                        null,
                        LocalDate.of(2026, 12, 8),
                        LocalDate.of(2026, 12, 1)
                )
        );

        verifyNoInteractions(movimentacaoRepository, movimentacaoMapper);
    }

    @Test
    void deveRejeitarPeriodoForaDoIntervaloSuportado() {
        when(contaRepository.existsById(contaId))
                .thenReturn(true);

        assertThrows(PeriodoConsultaInvalidoException.class,
                () -> movimentacaoService.listar(
                        contaId,
                        null,
                        LocalDate.of(10000, 1, 1),
                        null
                )
        );

        verifyNoInteractions(movimentacaoRepository, movimentacaoMapper);
    }

    @Test
    void deveSolicitarOrdenacaoDecrescentePorDataEId() {
        when(contaRepository.existsById(contaId))
                .thenReturn(true);
        when(movimentacaoRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of());

        movimentacaoService.listar(contaId, null, null, null);

        ArgumentCaptor<Sort> captor = ArgumentCaptor.forClass(Sort.class);
        verify(movimentacaoRepository).findAll(any(Specification.class), captor.capture());

        Sort ordenacao = captor.getValue();
        assertEquals(Sort.by(Sort.Order.desc("dataHora"), Sort.Order.desc("id")), ordenacao);
    }

    @Test
    void devePropagarFalhaInesperadaDoRepository() {
        when(contaRepository.existsById(contaId))
                .thenReturn(true);
        when(movimentacaoRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenThrow(new DataAccessResourceFailureException("Falha simulada no banco"));

        assertThrows(DataAccessResourceFailureException.class,
                () -> movimentacaoService.listar(contaId, null, null, null));

        verifyNoInteractions(movimentacaoMapper);
    }

    @ParameterizedTest
    @EnumSource(value = TipoMovimentacao.class, names = {"DEPOSITO"})
    void deveRegistrarMovimentacaoComNaturezaCorreta(TipoMovimentacao tipo) {
        when(contaRepository.findById(contaId))
                .thenReturn(Optional.of(conta));

        movimentacaoService.registrar(
                contaId,
                tipo,
                "Movimentação de teste",
                new BigDecimal("100.00"),
                dataHora
        );

        ArgumentCaptor<Movimentacao> captor = ArgumentCaptor.forClass(Movimentacao.class);
        verify(movimentacaoRepository).save(captor.capture());

        Movimentacao registrada = captor.getValue();
        NaturezaMovimentacao naturezaEsperada =
                tipo == TipoMovimentacao.PIX_ENVIADO
                        ? NaturezaMovimentacao.SAIDA
                        : NaturezaMovimentacao.ENTRADA;

        assertAll(
                () -> assertEquals(conta, registrada.getConta()),
                () -> assertEquals(tipo, registrada.getTipo()),
                () -> assertEquals(naturezaEsperada, registrada.getNatureza()),
                () -> assertEquals(new BigDecimal("100.00"), registrada.getValor()),
                () -> assertEquals(dataHora, registrada.getDataHora()),
                () -> assertEquals("Movimentação de teste", registrada.getDescricao()),
                () -> assertNull(registrada.getTransacaoPix())
        );
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {
            "0",
            "-10.00",
            "10.001",
            "100000000000000000.00"
    })
    void deveRejeitarValorInvalido(String valor) {
        BigDecimal valorInformado = valor == null ? null : new BigDecimal(valor);

        assertThrows(ValorMovimentacaoInvalidoException.class,
                () -> movimentacaoService.registrar(
                        contaId,
                        TipoMovimentacao.DEPOSITO,
                        "Depósito de teste",
                        valorInformado,
                        dataHora
                )
        );

        verifyNoInteractions(contaRepository, movimentacaoRepository);
    }

    @Test
    void deveNormalizarValorParaDuasCasasDecimais() {
        when(contaRepository.findById(contaId))
                .thenReturn(Optional.of(conta));

        movimentacaoService.registrar(
                contaId,
                TipoMovimentacao.DEPOSITO,
                "Depósito de teste",
                new BigDecimal("100.000"),
                dataHora
        );

        ArgumentCaptor<Movimentacao> captor = ArgumentCaptor.forClass(Movimentacao.class);

        verify(movimentacaoRepository).save(captor.capture());
        assertEquals(new BigDecimal("100.00"), captor.getValue().getValor());
    }

    @Test
    void deveRejeitarRegistroSemTipo() {
        assertThrows(ValorMovimentacaoInvalidoException.class,
                () -> movimentacaoService.registrar(
                        contaId,
                        null,
                        "Movimentação de teste",
                        new BigDecimal("100.00"),
                        dataHora
                )
        );

        verifyNoInteractions(contaRepository, movimentacaoRepository);
    }

    @Test
    void deveRejeitarRegistroSemDataHora() {
        assertThrows(ValorMovimentacaoInvalidoException.class,
                () -> movimentacaoService.registrar(
                        contaId,
                        TipoMovimentacao.DEPOSITO,
                        "Depósito de teste",
                        new BigDecimal("100.00"),
                        null
                )
        );

        verifyNoInteractions(contaRepository, movimentacaoRepository);
    }

    @Test
    void deveRejeitarDescricaoAcimaDoLimite() {
        assertThrows(ValorMovimentacaoInvalidoException.class,
                () -> movimentacaoService.registrar(
                        contaId,
                        TipoMovimentacao.DEPOSITO,
                        "A".repeat(256),
                        new BigDecimal("100.00"),
                        dataHora
                )
        );

        verifyNoInteractions(contaRepository, movimentacaoRepository);
    }

    @Test
    void deveRejeitarRegistroSemContaId() {
        assertThrows(ValorMovimentacaoInvalidoException.class,
                () -> movimentacaoService.registrar(
                        null,
                        TipoMovimentacao.DEPOSITO,
                        "Depósito de teste",
                        new BigDecimal("100.00"),
                        dataHora
                )
        );

        verifyNoInteractions(contaRepository, movimentacaoRepository);
    }

    @Test
    void deveRejeitarRegistroParaContaInexistente() {
        when(contaRepository.findById(contaId))
                .thenReturn(Optional.empty());

        assertThrows(ContaNaoEncontradaException.class,
                () -> movimentacaoService.registrar(
                        contaId,
                        TipoMovimentacao.DEPOSITO,
                        "Depósito de teste",
                        new BigDecimal("100.00"),
                        dataHora
                )
        );

        verifyNoInteractions(movimentacaoRepository);
    }

    private TransacaoPix criarPixConcluido() {
        Conta destino = new Conta();
        destino.setId(UUID.randomUUID());
        TransacaoPix pix = new TransacaoPix();
        pix.setId(UUID.randomUUID());
        pix.setContaOrigem(conta);
        pix.setContaDestino(destino);
        pix.setStatus(StatusPix.CONCLUIDA);
        pix.setValor(new BigDecimal("100.00"));
        pix.setDescricao("Pix de teste");
        pix.setDataHoraConfirmacao(dataHora);
        return pix;
    }

    @Test
    void deveRegistrarAsDuasMovimentacoesDoPixConcluido() {
        TransacaoPix pix = criarPixConcluido();
        Conta destino = pix.getContaDestino();
        when(contaRepository.findById(contaId)).thenReturn(Optional.of(conta));
        when(contaRepository.findById(destino.getId())).thenReturn(Optional.of(destino));

        movimentacaoService.registrarPix(pix);

        ArgumentCaptor<Movimentacao> captor = ArgumentCaptor.forClass(Movimentacao.class);
        verify(movimentacaoRepository, times(2)).save(captor.capture());
        List<Movimentacao> registros = captor.getAllValues();
        Movimentacao enviada = registros.get(0);
        Movimentacao recebida = registros.get(1);
        assertEquals(conta, enviada.getConta());
        assertEquals(destino, recebida.getConta());
        assertEquals(TipoMovimentacao.PIX_ENVIADO, enviada.getTipo());
        assertEquals(TipoMovimentacao.PIX_RECEBIDO, recebida.getTipo());
        assertEquals(NaturezaMovimentacao.SAIDA, enviada.getNatureza());
        assertEquals(NaturezaMovimentacao.ENTRADA, recebida.getNatureza());
        for (Movimentacao registro : registros) {
            assertSame(pix, registro.getTransacaoPix());
            assertEquals(pix.getValor(), registro.getValor());
            assertEquals(dataHora, registro.getDataHora());
            assertEquals(pix.getDescricao(), registro.getDescricao());
        }
    }

    @ParameterizedTest
    @EnumSource(value = TipoMovimentacao.class, names = {"PIX_ENVIADO", "PIX_RECEBIDO"})
    void deveRejeitarPixSemVinculo(TipoMovimentacao tipo) {
        assertThrows(ValorMovimentacaoInvalidoException.class, () ->
                movimentacaoService.registrar(contaId, tipo, "Pix", new BigDecimal("100.00"), dataHora));
        verifyNoInteractions(contaRepository, movimentacaoRepository);
    }

    @ParameterizedTest
    @EnumSource(value = StatusPix.class, names = {"AGUARDANDO_VERIFICACAO", "AGUARDANDO_CONFIRMACAO", "CANCELADA"})
    void deveRejeitarPixNaoConcluido(StatusPix status) {
        TransacaoPix pix = criarPixConcluido();
        pix.setStatus(status);
        assertThrows(ValorMovimentacaoInvalidoException.class, () -> movimentacaoService.registrarPix(pix));
        verifyNoInteractions(contaRepository, movimentacaoRepository);
    }

    @Test
    void deveRejeitarPixSemIdentificacao() {
        TransacaoPix pix = criarPixConcluido();
        pix.setId(null);
        assertThrows(ValorMovimentacaoInvalidoException.class, () -> movimentacaoService.registrarPix(pix));
        verifyNoInteractions(contaRepository, movimentacaoRepository);
    }

    @Test
    void deveRejeitarPixSemDataDeConfirmacao() {
        TransacaoPix pix = criarPixConcluido();
        pix.setDataHoraConfirmacao(null);
        assertThrows(ValorMovimentacaoInvalidoException.class, () -> movimentacaoService.registrarPix(pix));
        verifyNoInteractions(contaRepository, movimentacaoRepository);
    }

    @Test
    void deveRejeitarPixEntreMesmaConta() {
        TransacaoPix pix = criarPixConcluido();
        pix.setContaDestino(conta);
        assertThrows(ValorMovimentacaoInvalidoException.class, () -> movimentacaoService.registrarPix(pix));
        verifyNoInteractions(contaRepository, movimentacaoRepository);
    }
}
