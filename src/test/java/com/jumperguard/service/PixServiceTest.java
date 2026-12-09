
package com.jumperguard.service;

import com.jumperguard.dto.MlRequestDTO;
import com.jumperguard.dto.PixRequestDTO;
import com.jumperguard.dto.PixResponseDTO;
import com.jumperguard.exception.PixEstadoInvalidoException;
import com.jumperguard.exception.SaldoInsuficienteException;
import com.jumperguard.model.*;
import com.jumperguard.mapper.PixMapper;
import com.jumperguard.repository.ClienteRepository;
import com.jumperguard.repository.ContaRepository;
import com.jumperguard.repository.TransacaoPixRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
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

    @InjectMocks
    private PixService pixService;

    private Conta contaOrigem;
    private Conta contaDestino;
    private Cliente clienteOrigem;
    private Cliente clienteDestino;

    private UUID contaOrigemId;
    private UUID contaDestinoId;
    private UUID clienteDestinoId;

    private final String chavePix = "destino@teste.com";
    private final BigDecimal valor = new BigDecimal("100.00");

    @BeforeEach
    void configurarCenario() {
        contaOrigemId = UUID.randomUUID();
        contaDestinoId = UUID.randomUUID();
        clienteDestinoId = UUID.randomUUID();

        contaOrigem = mock(Conta.class);
        contaDestino = mock(Conta.class);

        clienteOrigem = mock(Cliente.class);
        clienteDestino = mock(Cliente.class);
    }

    private void configurarCenarioSolicitacaoPix() {

        when(contaOrigem.getId()).thenReturn(contaOrigemId);
        when(contaOrigem.getStatus()).thenReturn(StatusConta.ATIVA);
        when(contaOrigem.getSaldo()).thenReturn(new BigDecimal("1000.00"));
        when(contaOrigem.getTipo()).thenReturn(TipoConta.CORRENTE);
        when(contaOrigem.getCliente()).thenReturn(clienteOrigem);

        when(clienteOrigem.getDataNascimento())
                .thenReturn(LocalDate.of(1990, 5, 10));

        when(contaDestino.getId()).thenReturn(contaDestinoId);
        when(contaDestino.getStatus()).thenReturn(StatusConta.ATIVA);

        when(clienteDestino.getId()).thenReturn(clienteDestinoId);

        when(contaRepository.findById(contaOrigemId))
                .thenReturn(Optional.of(contaOrigem));

        when(clienteRepository.findByEmail(chavePix))
                .thenReturn(Optional.of(clienteDestino));

        when(contaRepository.findByClienteId(clienteDestinoId))
                .thenReturn(Optional.of(contaDestino));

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

        when(contaOrigem.getTipo()).thenReturn(TipoConta.CORRENTE);

    }

    private PixRequestDTO criarRequisicao() {
        return new PixRequestDTO(
                contaOrigemId,
                TipoChavePix.EMAIL,
                chavePix,
                valor,
                "Pix de teste"
        );
    }

    private PixResponseDTO criarResposta(
            StatusPix status,
            ClassificacaoRisco classificacaoRisco
    ) {
        return new PixResponseDTO(
                UUID.randomUUID(),
                contaOrigemId,
                contaDestinoId,
                "Cliente destinatário",
                "d***@teste.com",
                valor,
                "Pix de teste",
                status,
                classificacaoRisco,
                false,
                LocalDateTime.now(),
                null,
                null
        );
    }

    @Test
    @DisplayName("Deve solicitar Pix de baixo risco aguardando confirmação")
    void solicitarPix_deveSalvarComoAguardandoConfirmacao_quandoRiscoForBaixo() {

        configurarCenarioSolicitacaoPix();

        when(classificadorRisco.classificar(any(MlRequestDTO.class)))
                .thenReturn(ClassificacaoRisco.BAIXO);

        when(transacaoPixRepository.save(any(TransacaoPix.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(pixMapper.toResponseDTO(any(TransacaoPix.class)))
                .thenReturn(criarResposta(
                        StatusPix.AGUARDANDO_CONFIRMACAO,
                        ClassificacaoRisco.BAIXO
                ));

        PixResponseDTO resposta = pixService.solicitarPix(criarRequisicao());

        ArgumentCaptor<TransacaoPix> captor =
                ArgumentCaptor.forClass(TransacaoPix.class);

        verify(transacaoPixRepository).save(captor.capture());

        TransacaoPix transacaoSalva = captor.getValue();

        assertEquals(StatusPix.AGUARDANDO_CONFIRMACAO, transacaoSalva.getStatus());
        assertEquals(ClassificacaoRisco.BAIXO, transacaoSalva.getClassificacaoRisco());
        assertEquals(valor, transacaoSalva.getValor());
        assertEquals(contaOrigem, transacaoSalva.getContaOrigem());
        assertEquals(contaDestino, transacaoSalva.getContaDestino());

        assertEquals(StatusPix.AGUARDANDO_CONFIRMACAO, resposta.status());

        verify(contaService, never())
                .debitar(any(UUID.class), any(BigDecimal.class));

        verify(contaService, never())
                .creditar(any(UUID.class), any(BigDecimal.class));
    }

    @Test
    @DisplayName("Deve solicitar Pix de alto risco aguardando verificação")
    void solicitarPix_deveSalvarComoAguardandoVerificacao_quandoRiscoForAlto() {

        configurarCenarioSolicitacaoPix();

        when(classificadorRisco.classificar(any(MlRequestDTO.class)))
                .thenReturn(ClassificacaoRisco.ALTO);

        when(transacaoPixRepository.save(any(TransacaoPix.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(pixMapper.toResponseDTO(any(TransacaoPix.class)))
                .thenReturn(criarResposta(
                        StatusPix.AGUARDANDO_VERIFICACAO,
                        ClassificacaoRisco.ALTO
                ));

        PixResponseDTO resposta = pixService.solicitarPix(criarRequisicao());

        ArgumentCaptor<TransacaoPix> captor =
                ArgumentCaptor.forClass(TransacaoPix.class);

        verify(transacaoPixRepository).save(captor.capture());

        TransacaoPix transacaoSalva = captor.getValue();

        assertEquals(StatusPix.AGUARDANDO_VERIFICACAO, transacaoSalva.getStatus());
        assertEquals(ClassificacaoRisco.ALTO, transacaoSalva.getClassificacaoRisco());
        assertEquals(StatusPix.AGUARDANDO_VERIFICACAO, resposta.status());

        verify(contaService, never())
                .debitar(any(UUID.class), any(BigDecimal.class));

        verify(contaService, never())
                .creditar(any(UUID.class), any(BigDecimal.class));
    }

    @Test
    @DisplayName("Deve confirmar Pix realizando débito e crédito")
    void confirmarPix_deveDebitarOrigemECreditarDestino() {

        when(contaOrigem.getId()).thenReturn(contaOrigemId);
        when(contaDestino.getId()).thenReturn(contaDestinoId);

        TransacaoPix transacao = new TransacaoPix();

        transacao.setContaOrigem(contaOrigem);
        transacao.setContaDestino(contaDestino);
        transacao.setValor(valor);
        transacao.setStatus(StatusPix.AGUARDANDO_CONFIRMACAO);

        UUID transacaoId = UUID.randomUUID();

        when(transacaoPixRepository.buscarPorIdComBloqueio(transacaoId))
                .thenReturn(Optional.of(transacao));

        when(transacaoPixRepository.save(any(TransacaoPix.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(pixMapper.toResponseDTO(any(TransacaoPix.class)))
                .thenReturn(criarResposta(
                        StatusPix.CONCLUIDA,
                        ClassificacaoRisco.BAIXO
                ));

        PixResponseDTO resposta = pixService.confirmarPix(transacaoId);

        verify(contaService).debitar(contaOrigemId, valor);
        verify(contaService).creditar(contaDestinoId, valor);

        assertEquals(StatusPix.CONCLUIDA, transacao.getStatus());
        assertNotNull(transacao.getDataHoraConfirmacao());

        verify(transacaoPixRepository).save(transacao);

        assertEquals(StatusPix.CONCLUIDA, resposta.status());
    }

    @Test
    @DisplayName("Não deve confirmar Pix que não esteja aguardando confirmação")
    void confirmarPix_deveLancarExcecao_quandoEstadoForInvalido() {

        UUID transacaoId = UUID.randomUUID();

        TransacaoPix transacao = new TransacaoPix();
        transacao.setStatus(StatusPix.AGUARDANDO_VERIFICACAO);

        when(transacaoPixRepository.buscarPorIdComBloqueio(transacaoId))
                .thenReturn(Optional.of(transacao));

        assertThrows(
                PixEstadoInvalidoException.class,
                () -> pixService.confirmarPix(transacaoId)
        );

        verify(contaService, never())
                .debitar(any(UUID.class), any(BigDecimal.class));

        verify(contaService, never())
                .creditar(any(UUID.class), any(BigDecimal.class));

        verify(transacaoPixRepository, never())
                .save(any(TransacaoPix.class));
    }

    @Test
    @DisplayName("Não deve solicitar Pix quando o saldo for insuficiente")
    void solicitarPix_deveLancarExcecao_quandoSaldoForInsuficiente() {

        when(contaOrigem.getId()).thenReturn(contaOrigemId);
        when(contaOrigem.getStatus()).thenReturn(StatusConta.ATIVA);
        when(contaOrigem.getSaldo()).thenReturn(new BigDecimal("50.00"));

        when(contaRepository.findById(contaOrigemId))
                .thenReturn(Optional.of(contaOrigem));

        when(clienteRepository.findByEmail(chavePix))
                .thenReturn(Optional.of(clienteDestino));

        when(clienteDestino.getId()).thenReturn(clienteDestinoId);

        when(contaDestino.getId()).thenReturn(contaDestinoId);
        when(contaDestino.getStatus()).thenReturn(StatusConta.ATIVA);

        when(contaRepository.findByClienteId(clienteDestinoId))
                .thenReturn(Optional.of(contaDestino));

        PixRequestDTO requisicao = new PixRequestDTO(
                contaOrigemId,
                TipoChavePix.EMAIL,
                chavePix,
                new BigDecimal("100.00"),
                "Pix de teste"
        );

        assertThrows(
                SaldoInsuficienteException.class,
                () -> pixService.solicitarPix(requisicao)
        );

        verify(transacaoPixRepository, never())
                .save(any(TransacaoPix.class));

        verifyNoInteractions(classificadorRisco);

        verify(contaService, never())
                .debitar(any(UUID.class), any(BigDecimal.class));

        verify(contaService, never())
                .creditar(any(UUID.class), any(BigDecimal.class));
    }


}
