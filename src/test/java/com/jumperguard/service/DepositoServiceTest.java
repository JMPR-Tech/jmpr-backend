package com.jumperguard.service;

import com.jumperguard.dto.DepositoRequestDTO;
import com.jumperguard.dto.DepositoResponseDTO;
import com.jumperguard.exception.ContaInativaException;
import com.jumperguard.exception.ContaNaoEncontradaException;
import com.jumperguard.exception.DepositoNaoEncontradoException;
import com.jumperguard.exception.ValorMovimentacaoInvalidoException;
import com.jumperguard.mapper.DepositoMapper;
import com.jumperguard.model.Conta;
import com.jumperguard.model.Deposito;
import com.jumperguard.model.TipoMovimentacao;
import com.jumperguard.repository.ContaRepository;
import com.jumperguard.repository.DepositoRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DepositoServiceTest {

    @Mock
    private DepositoRepository depositoRepository;

    @Mock
    private ContaRepository contaRepository;

    @Mock
    private ContaService contaService;

    @Mock
    private DepositoMapper mapper;

    @Mock
    private MovimentacaoService movimentacaoService;

    @InjectMocks
    private DepositoService depositoService;

    private final UUID contaId = UUID.randomUUID();
    private final BigDecimal valor = new BigDecimal("100.00");

    @Test
    void deveCreditarSaldoESalvarDeposito() {
        Conta conta = mock(Conta.class);
        DepositoResponseDTO resposta = mock(DepositoResponseDTO.class);

        when(contaRepository.findById(contaId))
                .thenReturn(Optional.of(conta));

        when(depositoRepository.save(any(Deposito.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        when(mapper.toResponse(any(Deposito.class)))
                .thenReturn(resposta);

        DepositoResponseDTO resultado = depositoService.depositar(
                new DepositoRequestDTO(contaId, valor)
        );

        assertSame(resposta, resultado);

        InOrder ordem = inOrder(
                contaService,
                depositoRepository,
                movimentacaoService,
                mapper
        );

        ordem.verify(contaService).creditar(contaId, valor);

        ArgumentCaptor<Deposito> captor =
                ArgumentCaptor.forClass(Deposito.class);

        ordem.verify(depositoRepository).save(captor.capture());

        Deposito depositoSalvo = captor.getValue();

        assertSame(conta, depositoSalvo.getConta());
        assertEquals(valor, depositoSalvo.getValor());
        assertNotNull(depositoSalvo.getDataHora());

        ordem.verify(movimentacaoService).registrar(
                contaId,
                TipoMovimentacao.DEPOSITO,
                "Depósito realizado",
                depositoSalvo.getValor(),
                depositoSalvo.getDataHora()
        );

        ordem.verify(mapper).toResponse(depositoSalvo);

        verifyNoMoreInteractions(movimentacaoService);
    }

    @Test
    void naoDeveSalvarDepositoQuandoValorForInvalido() {
        doThrow(mock(ValorMovimentacaoInvalidoException.class))
                .when(contaService)
                .creditar(contaId, BigDecimal.ZERO);

        assertThrows(
                ValorMovimentacaoInvalidoException.class,
                () -> depositoService.depositar(
                        new DepositoRequestDTO(contaId, BigDecimal.ZERO)
                )
        );

        verify(depositoRepository, never()).save(any());
        verifyNoInteractions(movimentacaoService);
    }

    @Test
    void naoDeveSalvarDepositoQuandoContaNaoExistir() {
        doThrow(new ContaNaoEncontradaException("Conta não encontrada."))
                .when(contaService)
                .creditar(contaId, valor);

        assertThrows(
                ContaNaoEncontradaException.class,
                () -> depositoService.depositar(
                        new DepositoRequestDTO(contaId, valor)
                )
        );

        verify(depositoRepository, never()).save(any());
        verifyNoInteractions(movimentacaoService);
    }

    @Test
    void naoDeveSalvarDepositoQuandoContaEstiverInativa() {
        doThrow(mock(ContaInativaException.class))
                .when(contaService)
                .creditar(contaId, valor);

        assertThrows(
                ContaInativaException.class,
                () -> depositoService.depositar(
                        new DepositoRequestDTO(contaId, valor)
                )
        );

        verify(depositoRepository, never()).save(any());
        verifyNoInteractions(movimentacaoService);
    }

    @Test
    void deveListarTodosOsDepositos() {
        Deposito d1 = mock(Deposito.class);
        Deposito d2 = mock(Deposito.class);

        DepositoResponseDTO r1 = mock(DepositoResponseDTO.class);
        DepositoResponseDTO r2 = mock(DepositoResponseDTO.class);

        when(depositoRepository.findAll())
                .thenReturn(List.of(d1, d2));

        when(mapper.toResponse(d1)).thenReturn(r1);
        when(mapper.toResponse(d2)).thenReturn(r2);

        assertEquals(List.of(r1, r2), depositoService.listar());
    }

    @Test
    void deveListarDepositosDaConta() {
        Deposito deposito = mock(Deposito.class);
        DepositoResponseDTO resposta = mock(DepositoResponseDTO.class);

        when(contaRepository.existsById(contaId))
                .thenReturn(true);

        when(depositoRepository.findByContaId(contaId))
                .thenReturn(List.of(deposito));

        when(mapper.toResponse(deposito))
                .thenReturn(resposta);

        assertEquals(
                List.of(resposta),
                depositoService.listarPorConta(contaId)
        );
    }

    @Test
    void deveRetornarListaVaziaQuandoContaNaoTiverDepositos() {
        when(contaRepository.existsById(contaId))
                .thenReturn(true);

        when(depositoRepository.findByContaId(contaId))
                .thenReturn(List.of());

        assertTrue(depositoService.listarPorConta(contaId).isEmpty());
    }

    @Test
    void deveLancarExcecaoAoListarDepositosDeContaInexistente() {
        when(contaRepository.existsById(contaId))
                .thenReturn(false);

        assertThrows(
                ContaNaoEncontradaException.class,
                () -> depositoService.listarPorConta(contaId)
        );

        verify(depositoRepository, never()).findByContaId(any());
    }

    @Test
    void deveBuscarDepositoPorId() {
        UUID id = UUID.randomUUID();

        Deposito deposito = mock(Deposito.class);
        DepositoResponseDTO resposta = mock(DepositoResponseDTO.class);

        when(depositoRepository.findById(id))
                .thenReturn(Optional.of(deposito));

        when(mapper.toResponse(deposito))
                .thenReturn(resposta);

        assertSame(resposta, depositoService.buscarPorId(id));
    }

    @Test
    void deveLancarExcecaoQuandoDepositoNaoExistir() {
        UUID id = UUID.randomUUID();

        when(depositoRepository.findById(id))
                .thenReturn(Optional.empty());

        assertThrows(
                DepositoNaoEncontradoException.class,
                () -> depositoService.buscarPorId(id)
        );
    }

    @Test
    void naoDeveRegistrarMovimentacaoQuandoPersistenciaDoDepositoFalhar() {
        Conta conta = mock(Conta.class);

        when(contaRepository.findById(contaId))
                .thenReturn(Optional.of(conta));

        when(depositoRepository.save(any(Deposito.class)))
                .thenThrow(new DataAccessResourceFailureException(
                        "Falha ao persistir depósito."
                ));

        assertThrows(
                DataAccessResourceFailureException.class,
                () -> depositoService.depositar(
                        new DepositoRequestDTO(contaId, valor)
                )
        );

        verifyNoInteractions(movimentacaoService);
        verifyNoInteractions(mapper);
    }

    @Test
    void devePropagarExcecaoQuandoRegistroDaMovimentacaoFalhar() {
        Conta conta = mock(Conta.class);

        when(contaRepository.findById(contaId))
                .thenReturn(Optional.of(conta));

        when(depositoRepository.save(any(Deposito.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        doThrow(new DataAccessResourceFailureException(
                "Falha ao registrar movimentação."
        ))
                .when(movimentacaoService)
                .registrar(any(), any(), any(), any(), any());

        assertThrows(
                DataAccessResourceFailureException.class,
                () -> depositoService.depositar(
                        new DepositoRequestDTO(contaId, valor)
                )
        );

        verify(contaService).creditar(contaId, valor);
        verify(depositoRepository).save(any(Deposito.class));

        verify(movimentacaoService, times(1))
                .registrar(any(), any(), any(), any(), any());

        verifyNoInteractions(mapper);
    }
}