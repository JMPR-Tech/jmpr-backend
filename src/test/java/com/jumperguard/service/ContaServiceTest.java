package com.jumperguard.service;

import com.jumperguard.dto.ContaResponseDTO;
import com.jumperguard.dto.SaldoResponseDTO;
import com.jumperguard.exception.*;
import com.jumperguard.generator.NumeroContaGenerator;
import com.jumperguard.mapper.ContaMapper;
import com.jumperguard.model.Cliente;
import com.jumperguard.model.Conta;
import com.jumperguard.model.StatusConta;
import com.jumperguard.model.TipoConta;
import com.jumperguard.repository.ContaRepository;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContaServiceTest {
    @Mock
    private ContaRepository contaRepository;

    @Mock
    private ContaMapper contaMapper;

    @Mock
    private NumeroContaGenerator numeroContaGenerator;

    @Mock
    private EntityManager entityManager;

    @InjectMocks
    private ContaService contaService;

    private Cliente cliente;
    private Conta conta;

    @BeforeEach
    void setUp() {
        cliente = new Cliente();
        cliente.setId(UUID.randomUUID());
        cliente.setNomeCompleto("Cliente Teste");

        conta = new Conta();
        conta.setId(UUID.randomUUID());
        conta.setNumeroConta("12345678");
        conta.setTipo(TipoConta.CONTA_DIGITAL);
        conta.setStatus(StatusConta.ATIVA);
        conta.setSaldo(new BigDecimal("100.00"));
        conta.setCliente(cliente);
        conta.setDataCriacao(LocalDateTime.now());
    }

    @Test
    void deveBuscarContaExistente() {
        ContaResponseDTO dto = new ContaResponseDTO(
                conta.getId(), conta.getNumeroConta(),
                conta.getTipo(), conta.getStatus(),
                cliente.getId(), cliente.getNomeCompleto(),
                conta.getDataCriacao()
        );

        when(contaRepository.findById(conta.getId())).thenReturn(Optional.of(conta));
        when(contaMapper.toResponseDTO(conta)).thenReturn(dto);

        assertThat(contaService.buscar(conta.getId())).isEqualTo(dto);
    }

    @Test
    void deveConsultarSaldo() {
        SaldoResponseDTO dto = new SaldoResponseDTO(conta.getId(), conta.getSaldo());

        when(contaRepository.findById(conta.getId())).thenReturn(Optional.of(conta));
        when(contaMapper.toSaldoResponseDTO(conta)).thenReturn(dto);

        SaldoResponseDTO resultado = contaService.buscarSaldo(conta.getId());

        assertThat(resultado.contaId()).isEqualTo(conta.getId());
        assertThat(resultado.saldoDisponivel())
                .isEqualByComparingTo("100.00");
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void deveRejeitarConsultaDeContaInexistente(boolean consultarSaldo) {
        UUID id = UUID.randomUUID();

        when(contaRepository.findById(id))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> {
            if (consultarSaldo) {
                contaService.buscarSaldo(id);
            } else {
                contaService.buscar(id);
            }
        }).isInstanceOf(ContaNaoEncontradaException.class);
    }

    @Test
    void deveCriarContaDigital() {
        when(numeroContaGenerator.gerar()).thenReturn("12345678");
        simularInsercao("12345678", 1);
        simularRecuperacaoContaCriada("12345678");

        Conta resultado = contaService.criarConta(cliente);

        assertThat(resultado.getId()).isNotNull();
        assertThat(resultado.getNumeroConta()).isEqualTo("12345678");
        assertThat(resultado.getTipo()).isEqualTo(TipoConta.CONTA_DIGITAL);
        assertThat(resultado.getStatus()).isEqualTo(StatusConta.ATIVA);
        assertThat(resultado.getSaldo()).isEqualByComparingTo("0.00");
        assertThat(resultado.getCliente()).isEqualTo(cliente);
        assertThat(resultado.getDataCriacao()).isNotNull();
    }

    @Test
    void deveImpedirContaDuplicada() {
        when(contaRepository.existsByClienteId(cliente.getId()))
                .thenReturn(true);

        assertThatThrownBy(() -> contaService.criarConta(cliente))
                .isInstanceOf(ContaJaExistenteException.class);

        verifyNoInteractions(numeroContaGenerator);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void deveRejeitarClienteInvalido(boolean clienteNulo) {
        Cliente invalido = clienteNulo ? null : new Cliente();

        assertThatThrownBy(() -> contaService.criarConta(invalido))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(contaRepository);
    }

    @Test
    void deveGerarOutroNumeroEmCasoDeColisao() {
        when(numeroContaGenerator.gerar())
                .thenReturn("12345678", "87654321");

        simularInsercao("12345678", 0);
        simularInsercao("87654321", 1);
        simularRecuperacaoContaCriada("87654321");

        Conta resultado = contaService.criarConta(cliente);

        assertThat(resultado.getNumeroConta()).isEqualTo("87654321");
        verify(numeroContaGenerator, times(2)).gerar();
    }

    @Test
    void deveRespeitarLimiteDeTentativas() {
        when(numeroContaGenerator.gerar()).thenReturn("12345678");
        simularInsercao("12345678", 0);

        assertThatThrownBy(() -> contaService.criarConta(cliente))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Não foi possível gerar um número de conta disponível.");

        verify(numeroContaGenerator, times(10)).gerar();
    }

    @Test
    void deveCriarContaNaUltimaTentativa() {
        when(numeroContaGenerator.gerar()).thenReturn("12345678");

        when(contaRepository.inserirContaSeNumeroDisponivel(
                any(UUID.class), eq("12345678"),
                eq("CONTA_DIGITAL"), eq("ATIVA"),
                eq(new BigDecimal("0.00")),
                eq(cliente.getId()), any(LocalDateTime.class)
        )).thenReturn(0, 0, 0, 0, 0, 0, 0, 0, 0, 1);

        simularRecuperacaoContaCriada("12345678");

        assertThat(contaService.criarConta(cliente)).isNotNull();

        verify(numeroContaGenerator, times(10)).gerar();
    }

    @Test
    void deveFalharQuandoContaInseridaNaoForRecuperada() {
        when(numeroContaGenerator.gerar()).thenReturn("12345678");
        simularInsercao("12345678", 1);

        when(contaRepository.findById(any(UUID.class)))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> contaService.criarConta(cliente))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Não foi possível recuperar a conta digital criada.");
    }

    @Test
    void devePropagarViolacaoDeIntegridade() {
        when(numeroContaGenerator.gerar()).thenReturn("12345678");

        DataIntegrityViolationException erro =
                new DataIntegrityViolationException("Violação de integridade.");

        when(contaRepository.inserirContaSeNumeroDisponivel(
                any(UUID.class), anyString(),
                anyString(), anyString(),
                any(BigDecimal.class), any(UUID.class),
                any(LocalDateTime.class)
        )).thenThrow(erro);

        assertThatThrownBy(() -> contaService.criarConta(cliente))
                .isSameAs(erro);

        verify(numeroContaGenerator).gerar();
    }

    @ParameterizedTest
    @CsvSource({
            "true, 25.50, 125.50",
            "false, 25.50, 74.50",
            "true, 10.500, 110.50",
            "false, 100.00, 0.00"
    })
    void deveMovimentarSaldo(boolean credito, String valor, String esperado) {
        simularContaExistente();

        movimentar(credito, conta.getId(), new BigDecimal(valor));

        assertThat(conta.getSaldo())
                .isEqualTo(new BigDecimal(esperado));

        InOrder ordem = inOrder(contaRepository, entityManager);
        ordem.verify(contaRepository).findByIdForUpdate(conta.getId());
        ordem.verify(entityManager).flush();
        ordem.verify(entityManager).refresh(conta);
        ordem.verify(contaRepository).save(conta);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void deveRejeitarMovimentacaoDeContaInexistente(boolean credito) {
        when(contaRepository.findByIdForUpdate(conta.getId()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                movimentar(credito, conta.getId(), BigDecimal.ONE))
                .isInstanceOf(ContaNaoEncontradaException.class);

        verificarQueNaoHouvePersistencia();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void deveRejeitarIdentificadorNulo(boolean credito) {
        assertThatThrownBy(() ->
                movimentar(credito, null, BigDecimal.ONE))
                .isInstanceOf(ValorMovimentacaoInvalidoException.class);

        verifyNoInteractions(contaRepository, entityManager);
    }

    @ParameterizedTest
    @CsvSource({
            "true, BLOQUEADA",
            "false, BLOQUEADA",
            "true, ENCERRADA",
            "false, ENCERRADA"
    })
    void deveRejeitarContaInativa(boolean credito, StatusConta status) {
        conta.setStatus(status);
        simularContaExistente();

        assertThatThrownBy(() ->
                movimentar(credito, conta.getId(), BigDecimal.ONE))
                .isInstanceOf(ContaInativaException.class);

        verificarQueNaoHouvePersistencia();
    }

    @ParameterizedTest
    @CsvSource(value = {
            "true, NULL", "false, NULL",
            "true, 0", "false, 0",
            "true, -10", "false, -10",
            "true, 10.001", "false, 10.001",
            "true, 100000000000000000.00",
            "false, 100000000000000000.00"
    }, nullValues = "NULL")
    void deveRejeitarValorInvalido(boolean credito, String valor) {
        BigDecimal quantia = valor == null ? null : new BigDecimal(valor);

        assertThatThrownBy(() ->
                movimentar(credito, conta.getId(), quantia))
                .isInstanceOf(ValorMovimentacaoInvalidoException.class);

        assertThat(conta.getSaldo()).isEqualByComparingTo("100.00");
        verifyNoInteractions(contaRepository, entityManager);
    }

    @Test
    void deveRejeitarDebitoComSaldoInsuficiente() {
        simularContaExistente();

        assertThatThrownBy(() ->
                contaService.debitar(conta.getId(), new BigDecimal("100.01")))
                .isInstanceOf(SaldoInsuficienteException.class);

        assertThat(conta.getSaldo()).isEqualByComparingTo("100.00");
        verificarQueNaoHouvePersistencia();
    }

    @Test
    void deveRespeitarLimiteMaximoDeSaldo() {
        conta.setSaldo(new BigDecimal("99999999999999999.99"));
        simularContaExistente();

        assertThatThrownBy(() ->
                contaService.creditar(conta.getId(), new BigDecimal("0.01")))
                .isInstanceOf(ValorMovimentacaoInvalidoException.class);

        assertThat(conta.getSaldo())
                .isEqualByComparingTo("99999999999999999.99");

        verificarQueNaoHouvePersistencia();
    }

    @Test
    void devePermitirCreditoAteSaldoMaximo() {
        conta.setSaldo(new BigDecimal("99999999999999999.98"));
        simularContaExistente();

        contaService.creditar(conta.getId(), new BigDecimal("0.01"));

        assertThat(conta.getSaldo())
                .isEqualByComparingTo("99999999999999999.99");

        verify(contaRepository).save(conta);
    }

    @Test
    void deveRejeitarDebitoAposAtualizarSaldoDesatualizado() {
        simularContaExistente();

        doAnswer(invocation -> {
            conta.setSaldo(new BigDecimal("20.00"));
            return null;
        }).when(entityManager).refresh(conta);

        assertThatThrownBy(() ->
                contaService.debitar(conta.getId(), new BigDecimal("80.00")))
                .isInstanceOf(SaldoInsuficienteException.class);

        assertThat(conta.getSaldo()).isEqualByComparingTo("20.00");
        verificarQueNaoHouvePersistencia();
    }

    private void movimentar(boolean credito, UUID id, BigDecimal valor) {
        if (credito) {
            contaService.creditar(id, valor);
        } else {
            contaService.debitar(id, valor);
        }
    }

    private void simularContaExistente() {
        when(contaRepository.findByIdForUpdate(conta.getId()))
                .thenReturn(Optional.of(conta));
    }

    private void verificarQueNaoHouvePersistencia() {
        verify(contaRepository, never()).save(any(Conta.class));
    }

    private void simularInsercao(String numero, int resultado) {
        when(contaRepository.inserirContaSeNumeroDisponivel(
                any(UUID.class), eq(numero),
                eq("CONTA_DIGITAL"), eq("ATIVA"),
                eq(new BigDecimal("0.00")),
                eq(cliente.getId()), any(LocalDateTime.class)
        )).thenReturn(resultado);
    }

    private void simularRecuperacaoContaCriada(String numero) {
        when(contaRepository.findById(any(UUID.class)))
                .thenAnswer(invocation -> {
                    conta.setId(invocation.getArgument(0));
                    conta.setNumeroConta(numero);
                    conta.setSaldo(new BigDecimal("0.00"));

                    return Optional.of(conta);
                });
    }
}
