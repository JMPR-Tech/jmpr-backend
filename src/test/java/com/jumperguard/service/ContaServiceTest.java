package com.jumperguard.service;

import com.jumperguard.dto.ContaResponseDTO;
import com.jumperguard.dto.SaldoResponseDTO;
import com.jumperguard.exception.ContaJaExistenteException;
import com.jumperguard.exception.ContaNaoEncontradaException;
import com.jumperguard.mapper.ContaMapper;
import com.jumperguard.model.Cliente;
import com.jumperguard.model.Conta;
import com.jumperguard.model.StatusConta;
import com.jumperguard.model.TipoConta;
import com.jumperguard.repository.ContaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContaServiceTest {
    @Mock
    private ContaRepository contaRepository;

    @Mock
    private ContaMapper contaMapper;

    @InjectMocks
    private ContaService contaService;

    private UUID clienteId;
    private UUID contaId;
    private Cliente cliente;
    private Conta conta;

    @BeforeEach
    void setUp() {
        clienteId = UUID.randomUUID();
        contaId = UUID.randomUUID();

        cliente = new Cliente();
        cliente.setId(clienteId);
        cliente.setNomeCompleto("Cliente Teste");

        conta = new Conta();
        conta.setId(contaId);
        conta.setNumeroConta("12345678");
        conta.setTipo(TipoConta.CONTA_DIGITAL);
        conta.setStatus(StatusConta.ATIVA);
        conta.setSaldo(new BigDecimal("0.00"));
        conta.setCliente(cliente);
        conta.setDataCriacao(LocalDateTime.now());
    }

    @Test
    @DisplayName("Deve buscar uma conta existente")
    void deveBuscarContaExistente() {
        ContaResponseDTO responseDTO = new ContaResponseDTO(
                contaId,
                conta.getNumeroConta(),
                conta.getTipo(),
                conta.getStatus(),
                clienteId,
                cliente.getNomeCompleto(),
                conta.getDataCriacao()
        );

        when(contaRepository.findById(contaId)).thenReturn(Optional.of(conta));
        when(contaMapper.toResponseDTO(conta)).thenReturn(responseDTO);

        ContaResponseDTO resultado = contaService.buscar(contaId);

        assertNotNull(resultado);
        assertEquals(responseDTO, resultado);
        assertEquals(contaId, resultado.id());
        assertEquals("12345678", resultado.numeroConta());
        assertEquals(TipoConta.CONTA_DIGITAL, resultado.tipo());
        assertEquals(StatusConta.ATIVA, resultado.status());
        assertEquals(clienteId, resultado.clienteId());
        assertEquals("Cliente Teste", resultado.nomeCliente());
        assertEquals(conta.getDataCriacao(), resultado.dataCriacao());

        verify(contaRepository).findById(contaId);
        verify(contaMapper).toResponseDTO(conta);
        verify(contaRepository, never()).save(any(Conta.class));
    }

    @Test
    @DisplayName("Deve lançar exceção ao buscar conta inexistente")
    void deveLancarExcecaoAoBuscarContaInexistente() {
        when(contaRepository.findById(contaId)).thenReturn(Optional.empty());

        ContaNaoEncontradaException exception = assertThrows(
                ContaNaoEncontradaException.class,
                () -> contaService.buscar(contaId)
        );

        assertEquals("Conta não encontrada.", exception.getMessage());

        verify(contaRepository).findById(contaId);
        verifyNoInteractions(contaMapper);
    }

    @Test
    @DisplayName("Deve consultar o saldo de uma conta existente")
    void deveConsultarSaldoContaExistente() {
        BigDecimal saldo = new BigDecimal("150.75");
        conta.setSaldo(saldo);

        SaldoResponseDTO responseDTO = new SaldoResponseDTO(contaId, saldo);

        when(contaRepository.findById(contaId)).thenReturn(Optional.of(conta));
        when(contaMapper.toSaldoResponseDTO(conta)).thenReturn(responseDTO);

        SaldoResponseDTO resultado = contaService.buscarSaldo(contaId);

        assertNotNull(resultado);
        assertEquals(contaId, resultado.contaId());
        assertEquals(saldo, resultado.saldoDisponivel());

        verify(contaRepository).findById(contaId);
        verify(contaMapper).toSaldoResponseDTO(conta);
        verify(contaRepository, never()).save(any(Conta.class));
    }

    @Test
    @DisplayName("Deve lançar exceção ao consultar saldo de conta inexistente")
    void deveLancarExcecaoAoConsultarSaldoContaInexistente() {
        when(contaRepository.findById(contaId)).thenReturn(Optional.empty());

        ContaNaoEncontradaException exception = assertThrows(
                ContaNaoEncontradaException.class,
                () -> contaService.buscarSaldo(contaId)
        );

        assertEquals("Conta não encontrada.", exception.getMessage());

        verify(contaRepository).findById(contaId);
        verifyNoInteractions(contaMapper);
    }

    @Test
    @DisplayName("Deve criar uma conta digital com saldo inicial zero")
    void deveCriarContaDigital() {
        when(contaRepository.existsByClienteId(clienteId)).thenReturn(false);
        when(contaRepository.existsByNumeroConta(anyString())).thenReturn(false);
        when(contaRepository.save(any(Conta.class)))
                .thenAnswer(invocation -> {
                    Conta contaSalva = invocation.getArgument(0);
                    contaSalva.setId(contaId);
                    return contaSalva;
                });

        Conta resultado = contaService.criarConta(cliente);
        ArgumentCaptor<Conta> captor = ArgumentCaptor.forClass(Conta.class);

        verify(contaRepository).save(captor.capture());

        Conta contaPersistida = captor.getValue();

        assertNotNull(resultado);
        assertEquals(contaId, resultado.getId());
        assertSame(contaPersistida, resultado);

        assertNotNull(contaPersistida.getNumeroConta());
        assertTrue(contaPersistida.getNumeroConta().matches("\\d{8}"));

        assertEquals(TipoConta.CONTA_DIGITAL, contaPersistida.getTipo());
        assertEquals(StatusConta.ATIVA, contaPersistida.getStatus());
        assertEquals(new BigDecimal("0.00"), contaPersistida.getSaldo());

        assertSame(cliente, contaPersistida.getCliente());
        assertEquals(clienteId, contaPersistida.getCliente().getId());
        assertNotNull(contaPersistida.getDataCriacao());

        verify(contaRepository).existsByClienteId(clienteId);
        verify(contaRepository).existsByNumeroConta(contaPersistida.getNumeroConta());
        verifyNoInteractions(contaMapper);
    }

    @Test
    @DisplayName("Deve impedir a criação de uma segunda conta para o cliente")
    void deveImpedirCriacaoDeContaDuplicada() {
        when(contaRepository.existsByClienteId(clienteId)).thenReturn(true);

        ContaJaExistenteException exception = assertThrows(
                ContaJaExistenteException.class,
                () -> contaService.criarConta(cliente)
        );

        assertEquals("O cliente já possui uma conta digital.", exception.getMessage());

        verify(contaRepository).existsByClienteId(clienteId);
        verify(contaRepository, never()).existsByNumeroConta(anyString());
        verify(contaRepository, never()).save(any(Conta.class));
        verifyNoInteractions(contaMapper);
    }

    @Test
    @DisplayName("Deve impedir a criação de conta para cliente nulo")
    void deveImpedirCriacaoDeContaParaClienteNulo() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> contaService.criarConta(null)
        );

        assertEquals("É necessário um cliente cadastrado para criar uma conta.", exception.getMessage());

        verifyNoInteractions(contaRepository, contaMapper);
    }

    @Test
    @DisplayName("Deve impedir a criação de conta para cliente sem UUID")
    void deveImpedirCriacaoDeContaParaClienteSemId() {
        Cliente clienteSemId = new Cliente();

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> contaService.criarConta(clienteSemId)
        );

        assertEquals("É necessário um cliente cadastrado para criar uma conta.", exception.getMessage());

        verifyNoInteractions(contaRepository, contaMapper);
    }

    @Test
    @DisplayName("Deve realizar nova tentativa quando o número da conta já existir")
    void deveGerarOutroNumeroQuandoNumeroContaJaExistir() {
        when(contaRepository.existsByClienteId(clienteId)).thenReturn(false);
        when(contaRepository.existsByNumeroConta(anyString())).thenReturn(true, false);
        when(contaRepository.save(any(Conta.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Conta resultado = contaService.criarConta(cliente);

        assertNotNull(resultado);
        assertNotNull(resultado.getNumeroConta());
        assertTrue(resultado.getNumeroConta().matches("\\d{8}"));

        verify(contaRepository).existsByClienteId(clienteId);

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);

        verify(contaRepository, times(2)).existsByNumeroConta(captor.capture());

        assertEquals(captor.getAllValues().get(1), resultado.getNumeroConta());

        verify(contaRepository).save(resultado);
        verifyNoInteractions(contaMapper);
    }

    @Test
    @DisplayName("Deve lançar exceção ao esgotar as tentativas de geração")
    void deveLancarExcecaoAoEsgotarTentativasDeGeracao() {
        when(contaRepository.existsByClienteId(clienteId)).thenReturn(false);
        when(contaRepository.existsByNumeroConta(anyString())).thenReturn(true);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> contaService.criarConta(cliente)
        );

        assertEquals("Não foi possível gerar um número de conta disponível.", exception.getMessage());

        verify(contaRepository).existsByClienteId(clienteId);
        verify(contaRepository, times(10)).existsByNumeroConta(anyString());
        verify(contaRepository, never()).save(any(Conta.class));
        verifyNoInteractions(contaMapper);
    }
}
