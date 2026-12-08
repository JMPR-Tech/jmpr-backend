package com.jumperguard.service;

import com.jumperguard.dto.ContaResponseDTO;
import com.jumperguard.dto.SaldoResponseDTO;
import com.jumperguard.exception.ContaInativaException;
import com.jumperguard.exception.SaldoInsuficienteException;
import com.jumperguard.exception.ValorMovimentacaoInvalidoException;
import com.jumperguard.exception.ContaJaExistenteException;
import com.jumperguard.exception.ContaNaoEncontradaException;
import com.jumperguard.generator.NumeroContaGenerator;
import com.jumperguard.mapper.ContaMapper;
import com.jumperguard.model.Cliente;
import com.jumperguard.model.Conta;
import com.jumperguard.model.StatusConta;
import com.jumperguard.model.TipoConta;
import com.jumperguard.repository.ContaRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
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
        conta.setSaldo(new BigDecimal("0.00"));
        conta.setCliente(cliente);
        conta.setDataCriacao(LocalDateTime.now());
    }

    @Test
    void deveBuscarContaExistente() {
        ContaResponseDTO responseDTO = new ContaResponseDTO(
                conta.getId(),
                conta.getNumeroConta(),
                conta.getTipo(),
                conta.getStatus(),
                cliente.getId(),
                cliente.getNomeCompleto(),
                conta.getDataCriacao()
        );

        when(contaRepository.findById(conta.getId())).thenReturn(Optional.of(conta));
        when(contaMapper.toResponseDTO(conta)).thenReturn(responseDTO);

        ContaResponseDTO resultado = contaService.buscar(conta.getId());

        assertThat(resultado).isEqualTo(responseDTO);

        verify(contaRepository).findById(conta.getId());
        verify(contaMapper).toResponseDTO(conta);
        verifyNoInteractions(numeroContaGenerator);
    }

    @Test
    void deveLancarExcecaoAoBuscarContaInexistente() {
        UUID id = UUID.randomUUID();

        when(contaRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> contaService.buscar(id))
                .isInstanceOf(ContaNaoEncontradaException.class)
                .hasMessage("Conta não encontrada.");

        verify(contaRepository).findById(id);
        verifyNoInteractions(contaMapper, numeroContaGenerator);
    }

    @Test
    void deveConsultarSaldoContaExistente() {
        conta.setSaldo(new BigDecimal("150.75"));

        SaldoResponseDTO responseDTO = new SaldoResponseDTO(conta.getId(), conta.getSaldo());

        when(contaRepository.findById(conta.getId())).thenReturn(Optional.of(conta));
        when(contaMapper.toSaldoResponseDTO(conta)).thenReturn(responseDTO);

        SaldoResponseDTO resultado = contaService.buscarSaldo(conta.getId());

        assertThat(resultado.contaId()).isEqualTo(conta.getId());
        assertThat(resultado.saldoDisponivel()).isEqualByComparingTo("150.75");

        verify(contaRepository).findById(conta.getId());
        verify(contaMapper).toSaldoResponseDTO(conta);
        verifyNoInteractions(numeroContaGenerator);
    }

    @Test
    void deveLancarExcecaoAoConsultarSaldoContaInexistente() {
        UUID id = UUID.randomUUID();

        when(contaRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> contaService.buscarSaldo(id))
                .isInstanceOf(ContaNaoEncontradaException.class)
                .hasMessage("Conta não encontrada.");

        verify(contaRepository).findById(id);
        verifyNoInteractions(contaMapper, numeroContaGenerator);
    }

    @Test
    void deveCriarContaDigital() {
        when(contaRepository.existsByClienteId(cliente.getId())).thenReturn(false);
        when(numeroContaGenerator.gerar()).thenReturn("12345678");

        simularInsercaoComSucesso("12345678");

        when(contaRepository.findById(any(UUID.class)))
                .thenAnswer(invocation -> {
                    UUID id = invocation.getArgument(0);
                    conta.setId(id);
                    return Optional.of(conta);
                });

        Conta resultado = contaService.criarConta(cliente);

        assertThat(resultado).isNotNull();
        assertThat(resultado.getId()).isNotNull();
        assertThat(resultado.getNumeroConta()).matches("[0-9]{8}");
        assertThat(resultado.getTipo()).isEqualTo(TipoConta.CONTA_DIGITAL);
        assertThat(resultado.getStatus()).isEqualTo(StatusConta.ATIVA);
        assertThat(resultado.getSaldo()).isEqualTo(new BigDecimal("0.00"));
        assertThat(resultado.getCliente()).isEqualTo(cliente);
        assertThat(resultado.getDataCriacao()).isNotNull();

        ArgumentCaptor<UUID> idCaptor =
                ArgumentCaptor.forClass(UUID.class);

        ArgumentCaptor<LocalDateTime> dataCaptor =
                ArgumentCaptor.forClass(LocalDateTime.class);

        verify(contaRepository).inserirContaSeNumeroDisponivel(
                idCaptor.capture(),
                eq("12345678"),
                eq("CONTA_DIGITAL"),
                eq("ATIVA"),
                eq(new BigDecimal("0.00")),
                eq(cliente.getId()),
                dataCaptor.capture()
        );

        assertThat(idCaptor.getValue()).isEqualTo(resultado.getId());
        assertThat(dataCaptor.getValue()).isNotNull();

        verify(contaRepository).findById(idCaptor.getValue());
        verify(numeroContaGenerator).gerar();
        verify(contaRepository, never()).save(any(Conta.class));
        verifyNoInteractions(contaMapper);
    }

    @Test
    void deveImpedirCriacaoDeContaDuplicada() {
        when(contaRepository.existsByClienteId(cliente.getId())).thenReturn(true);

        assertThatThrownBy(() -> contaService.criarConta(cliente))
                .isInstanceOf(ContaJaExistenteException.class)
                .hasMessage("O cliente já possui uma conta digital.");

        verify(contaRepository).existsByClienteId(cliente.getId());
        verifyNoMoreInteractions(contaRepository);
        verifyNoInteractions(numeroContaGenerator, contaMapper);
    }

    @Test
    void deveImpedirCriacaoDeContaParaClienteNulo() {
        assertThatThrownBy(() -> contaService.criarConta(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("É necessário um cliente cadastrado para criar uma conta.");

        verifyNoInteractions(contaRepository, numeroContaGenerator, contaMapper);
    }

    @Test
    void deveImpedirCriacaoDeContaParaClienteSemId() {
        Cliente clienteSemId = new Cliente();

        assertThatThrownBy(() -> contaService.criarConta(clienteSemId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("É necessário um cliente cadastrado para criar uma conta.");

        verifyNoInteractions(contaRepository, numeroContaGenerator, contaMapper);
    }

    @Test
    void deveGerarOutroNumeroQuandoNumeroContaJaExistir() {
        when(contaRepository.existsByClienteId(cliente.getId())).thenReturn(false);
        when(numeroContaGenerator.gerar()).thenReturn("12345678", "87654321");
        when(contaRepository.inserirContaSeNumeroDisponivel(
                any(UUID.class),
                eq("12345678"),
                eq("CONTA_DIGITAL"),
                eq("ATIVA"),
                eq(new BigDecimal("0.00")),
                eq(cliente.getId()),
                any(LocalDateTime.class)
        )).thenReturn(0);

        simularInsercaoComSucesso("87654321");

        conta.setNumeroConta("87654321");

        when(contaRepository.findById(any(UUID.class)))
                .thenAnswer(invocation -> {
                    conta.setId(invocation.getArgument(0));
                    return Optional.of(conta);
                });

        Conta resultado = contaService.criarConta(cliente);

        assertThat(resultado.getNumeroConta()).isEqualTo("87654321");

        ArgumentCaptor<String> numeroCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<UUID> idCaptor = ArgumentCaptor.forClass(UUID.class);
        ArgumentCaptor<LocalDateTime> dataCaptor = ArgumentCaptor.forClass(LocalDateTime.class);

        verify(contaRepository, times(2))
                .inserirContaSeNumeroDisponivel(
                        idCaptor.capture(),
                        numeroCaptor.capture(),
                        eq("CONTA_DIGITAL"),
                        eq("ATIVA"),
                        eq(new BigDecimal("0.00")),
                        eq(cliente.getId()),
                        dataCaptor.capture()
                );

        assertThat(numeroCaptor.getAllValues()).containsExactly("12345678", "87654321");
        assertThat(idCaptor.getAllValues()).containsOnly(resultado.getId());
        assertThat(dataCaptor.getAllValues()).containsOnly(dataCaptor.getAllValues().getFirst());

        verify(numeroContaGenerator, times(2)).gerar();
        verify(contaRepository).findById(resultado.getId());
        verify(contaRepository, never()).save(any(Conta.class));
    }

    @Test
    void deveLancarExcecaoAoEsgotarTentativasDeGeracao() {
        when(contaRepository.existsByClienteId(cliente.getId())).thenReturn(false);
        when(numeroContaGenerator.gerar()).thenReturn("12345678");
        when(contaRepository.inserirContaSeNumeroDisponivel(
                any(UUID.class),
                anyString(),
                eq("CONTA_DIGITAL"),
                eq("ATIVA"),
                eq(new BigDecimal("0.00")),
                eq(cliente.getId()),
                any(LocalDateTime.class)
        )).thenReturn(0);

        assertThatThrownBy(() -> contaService.criarConta(cliente))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Não foi possível gerar um número de conta disponível.");

        verify(numeroContaGenerator, times(10)).gerar();
        verify(contaRepository, times(10))
                .inserirContaSeNumeroDisponivel(
                        any(UUID.class),
                        anyString(),
                        eq("CONTA_DIGITAL"),
                        eq("ATIVA"),
                        eq(new BigDecimal("0.00")),
                        eq(cliente.getId()),
                        any(LocalDateTime.class)
                );
        verify(contaRepository, never()).findById(any(UUID.class));
        verify(contaRepository, never()).save(any(Conta.class));
        verifyNoInteractions(contaMapper);
    }

    @Test
    void deveCriarContaNaUltimaTentativaPermitida() {
        when(contaRepository.existsByClienteId(cliente.getId())).thenReturn(false);
        when(numeroContaGenerator.gerar())
                .thenReturn(
                        "11111111",
                        "22222222",
                        "33333333",
                        "44444444",
                        "55555555",
                        "66666666",
                        "77777777",
                        "88888888",
                        "99999999",
                        "12345678"
                );

        when(contaRepository.inserirContaSeNumeroDisponivel(
                any(UUID.class),
                anyString(),
                eq("CONTA_DIGITAL"),
                eq("ATIVA"),
                eq(new BigDecimal("0.00")),
                eq(cliente.getId()),
                any(LocalDateTime.class)
        )).thenReturn(0, 0, 0, 0, 0, 0, 0, 0, 0, 1);

        when(contaRepository.findById(any(UUID.class)))
                .thenAnswer(invocation -> {
                    conta.setId(invocation.getArgument(0));
                    return Optional.of(conta);
                });

        Conta resultado = contaService.criarConta(cliente);

        assertThat(resultado.getNumeroConta()).isEqualTo("12345678");

        verify(numeroContaGenerator, times(10)).gerar();
        verify(contaRepository, times(10))
                .inserirContaSeNumeroDisponivel(
                        any(UUID.class),
                        anyString(),
                        eq("CONTA_DIGITAL"),
                        eq("ATIVA"),
                        eq(new BigDecimal("0.00")),
                        eq(cliente.getId()),
                        any(LocalDateTime.class)
                );

        verify(contaRepository).findById(resultado.getId());
    }

    @Test
    void deveLancarExcecaoQuandoNaoRecuperarContaInserida() {
        when(contaRepository.existsByClienteId(cliente.getId())).thenReturn(false);
        when(numeroContaGenerator.gerar()).thenReturn("12345678");

        simularInsercaoComSucesso("12345678");

        when(contaRepository.findById(any(UUID.class))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> contaService.criarConta(cliente))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Não foi possível recuperar a conta digital criada.");

        verify(numeroContaGenerator).gerar();
        verify(contaRepository).findById(any(UUID.class));
        verifyNoInteractions(contaMapper);
    }

    @Test
    void devePropagarOutrasViolacoesDeIntegridadeSemRepetirInsercao() {
        when(contaRepository.existsByClienteId(cliente.getId())).thenReturn(false);
        when(numeroContaGenerator.gerar()).thenReturn("12345678");

        DataIntegrityViolationException excecao = new DataIntegrityViolationException("Violação de restrição de integridade.");

        when(contaRepository.inserirContaSeNumeroDisponivel(
                any(UUID.class),
                eq("12345678"),
                eq("CONTA_DIGITAL"),
                eq("ATIVA"),
                eq(new BigDecimal("0.00")),
                eq(cliente.getId()),
                any(LocalDateTime.class)
        )).thenThrow(excecao);

        assertThatThrownBy(() -> contaService.criarConta(cliente)).isSameAs(excecao);

        verify(numeroContaGenerator).gerar();
        verify(contaRepository).inserirContaSeNumeroDisponivel(
                any(UUID.class),
                eq("12345678"),
                eq("CONTA_DIGITAL"),
                eq("ATIVA"),
                eq(new BigDecimal("0.00")),
                eq(cliente.getId()),
                any(LocalDateTime.class)
        );

        verify(contaRepository, never()).findById(any(UUID.class));
        verifyNoInteractions(contaMapper);
    }

    @ParameterizedTest
    @CsvSource({"true, 25.50, 125.50", "false, 25.50, 74.50",
            "true, 10.500, 110.50", "false, 10.500, 89.50",
            "true, 0.01, 100.01", "false, 0.01, 99.99",
            "false, 100.00, 0.00"})
    void deveMovimentarSaldoComSucesso(boolean credito, String valor, String esperado) {
        conta.setSaldo(new BigDecimal("100.00"));
        simularContaBloqueadaParaEscrita();

        movimentar(credito, conta.getId(), new BigDecimal(valor));

        verificarMovimentacaoPersistida(esperado);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void deveRejeitarContaInexistente(boolean credito) {
        when(contaRepository.findByIdForUpdate(conta.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> movimentar(credito, conta.getId(), BigDecimal.ONE))
                .isInstanceOf(ContaNaoEncontradaException.class)
                .hasMessage("Conta não encontrada.");

        verificarMovimentacaoRejeitada("0.00");
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void deveRejeitarIdentificadorNulo(boolean credito) {
        assertThatThrownBy(() -> movimentar(credito, null, BigDecimal.ONE))
                .isInstanceOf(ValorMovimentacaoInvalidoException.class)
                .hasMessage("O identificador da conta deve ser informado.");

        verifyNoInteractions(contaRepository, contaMapper, numeroContaGenerator);
    }

    @ParameterizedTest
    @CsvSource({"true, BLOQUEADA", "false, BLOQUEADA",
            "true, ENCERRADA", "false, ENCERRADA"})
    void deveRejeitarContaInativa(boolean credito, StatusConta status) {
        conta.setSaldo(new BigDecimal("100.00"));
        conta.setStatus(status);
        simularContaBloqueadaParaEscrita();

        assertThatThrownBy(() -> movimentar(credito, conta.getId(), BigDecimal.ONE))
                .isInstanceOf(ContaInativaException.class)
                .hasMessage("A conta precisa estar ativa para realizar movimentações financeiras.");

        verificarMovimentacaoRejeitada("100.00");
    }

    @ParameterizedTest
    @CsvSource(value = {
            "true|NULL|O valor da movimentação deve ser informado.",
            "false|NULL|O valor da movimentação deve ser informado.",
            "true|0.00|O valor da movimentação deve ser maior que zero.",
            "false|0.00|O valor da movimentação deve ser maior que zero.",
            "true|-10.00|O valor da movimentação deve ser maior que zero.",
            "false|-10.00|O valor da movimentação deve ser maior que zero.",
            "true|10.001|O valor da movimentação deve possuir no máximo duas casas decimais significativas.",
            "false|10.001|O valor da movimentação deve possuir no máximo duas casas decimais significativas.",
            "true|100000000000000000.00|O valor da movimentação ultrapassa o limite suportado.",
            "false|100000000000000000.00|O valor da movimentação ultrapassa o limite suportado."
    }, delimiter = '|', nullValues = "NULL")
    void deveRejeitarValorInvalido(boolean credito, String valor, String mensagem) {
        conta.setSaldo(new BigDecimal("100.00"));
        BigDecimal valorMovimentacao = valor == null ? null : new BigDecimal(valor);

        assertThatThrownBy(() -> movimentar(credito, conta.getId(), valorMovimentacao))
                .isInstanceOf(ValorMovimentacaoInvalidoException.class)
                .hasMessage(mensagem);

        assertThat(conta.getSaldo()).isEqualTo(new BigDecimal("100.00"));
        verifyNoInteractions(contaRepository, contaMapper, numeroContaGenerator);
    }

    @Test
    void deveRejeitarCreditoQueUltrapassaSaldoMaximo() {
        conta.setSaldo(new BigDecimal("99999999999999999.99"));
        simularContaBloqueadaParaEscrita();

        assertThatThrownBy(() -> contaService.creditar(conta.getId(), new BigDecimal("0.01")))
                .isInstanceOf(ValorMovimentacaoInvalidoException.class)
                .hasMessage("A operação ultrapassa o limite de saldo suportado.");

        verificarMovimentacaoRejeitada("99999999999999999.99");
    }

    @Test
    void devePermitirCreditoAteSaldoMaximo() {
        conta.setSaldo(new BigDecimal("99999999999999999.98"));
        simularContaBloqueadaParaEscrita();

        contaService.creditar(conta.getId(), new BigDecimal("0.01"));

        verificarMovimentacaoPersistida("99999999999999999.99");
    }

    @ParameterizedTest
    @CsvSource({"100.00, 100.01", "0.00, 0.01"})
    void deveRejeitarDebitoComSaldoInsuficiente(String saldo, String valor) {
        conta.setSaldo(new BigDecimal(saldo));
        simularContaBloqueadaParaEscrita();

        assertThatThrownBy(() -> contaService.debitar(conta.getId(), new BigDecimal(valor)))
                .isInstanceOf(SaldoInsuficienteException.class)
                .hasMessage("Saldo insuficiente para realizar a operação.");

        verificarMovimentacaoRejeitada(saldo);
    }

    private void movimentar(boolean credito, UUID id, BigDecimal valor) {
        if (credito) {
            contaService.creditar(id, valor);
        } else {
            contaService.debitar(id, valor);
        }
    }

    private void simularContaBloqueadaParaEscrita() {
        when(contaRepository.findByIdForUpdate(conta.getId())).thenReturn(Optional.of(conta));
    }

    private void verificarMovimentacaoPersistida(String saldoEsperado) {
        assertThat(conta.getSaldo()).isEqualTo(new BigDecimal(saldoEsperado));
        org.mockito.InOrder ordem = inOrder(contaRepository);
        ordem.verify(contaRepository).findByIdForUpdate(conta.getId());
        ordem.verify(contaRepository).save(same(conta));
        verifyNoMoreInteractions(contaRepository);
        verifyNoInteractions(contaMapper, numeroContaGenerator);
    }

    private void verificarMovimentacaoRejeitada(String saldoEsperado) {
        assertThat(conta.getSaldo()).isEqualTo(new BigDecimal(saldoEsperado));
        verify(contaRepository).findByIdForUpdate(conta.getId());
        verify(contaRepository, never()).save(any(Conta.class));
        verifyNoMoreInteractions(contaRepository);
        verifyNoInteractions(contaMapper, numeroContaGenerator);
    }

    private void simularInsercaoComSucesso(String numeroConta) {
        when(contaRepository.inserirContaSeNumeroDisponivel(
                any(UUID.class),
                eq(numeroConta),
                eq("CONTA_DIGITAL"),
                eq("ATIVA"),
                eq(new BigDecimal("0.00")),
                eq(cliente.getId()),
                any(LocalDateTime.class)
        )).thenReturn(1);
    }
}
