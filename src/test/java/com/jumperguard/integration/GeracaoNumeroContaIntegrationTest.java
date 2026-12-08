package com.jumperguard.integration;

import com.jumperguard.dto.ClienteRequestDTO;
import com.jumperguard.dto.ClienteResponseDTO;
import com.jumperguard.generator.NumeroContaGenerator;
import com.jumperguard.model.Conta;
import com.jumperguard.model.StatusConta;
import com.jumperguard.model.TipoConta;
import com.jumperguard.repository.ClienteRepository;
import com.jumperguard.repository.ContaRepository;
import com.jumperguard.service.ClienteService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
class GeracaoNumeroContaIntegrationTest {
    private static final String NUMERO_CONTA_EXISTENTE = "12345678";
    private static final String NUMERO_CONTA_ALTERNATIVO = "87654321";
    private static final AtomicInteger contadorTelefones = new AtomicInteger(0);

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private ContaRepository contaRepository;

    @MockitoBean
    private NumeroContaGenerator numeroContaGenerator;

    @BeforeEach
    void setUp() {
        limparBanco();
    }

    @AfterEach
    void tearDown() {
        limparBanco();
    }

    @Test
    void deveGerarOutroNumeroQuandoOcorrerColisaoReal() {
        when(numeroContaGenerator.gerar()).thenReturn(NUMERO_CONTA_EXISTENTE, NUMERO_CONTA_EXISTENTE, NUMERO_CONTA_ALTERNATIVO);

        ClienteResponseDTO primeiroCliente =
                clienteService.cadastrar(
                        criarClienteDTO(
                                "Primeiro Cliente",
                                "12345678901",
                                "primeiro@jumperguard.com"
                        )
                );

        Conta primeiraConta = buscarConta(primeiroCliente.id());

        ClienteResponseDTO segundoCliente =
                clienteService.cadastrar(
                        criarClienteDTO(
                                "Segundo Cliente",
                                "98765432100",
                                "segundo@jumperguard.com"
                        )
                );

        Conta segundaConta = buscarConta(segundoCliente.id());

        assertThat(primeiraConta.getNumeroConta()).isEqualTo(NUMERO_CONTA_EXISTENTE);
        assertThat(segundaConta.getNumeroConta()).isEqualTo(NUMERO_CONTA_ALTERNATIVO);
        assertThat(primeiraConta.getId()).isNotEqualTo(segundaConta.getId());
        assertThat(buscarConta(primeiroCliente.id()).getId()).isEqualTo(primeiraConta.getId());

        validarContaDigital(primeiraConta, primeiroCliente.id());
        validarContaDigital(segundaConta, segundoCliente.id());

        assertThat(clienteRepository.count()).isEqualTo(2);
        assertThat(contaRepository.count()).isEqualTo(2);

        verify(numeroContaGenerator, times(3)).gerar();
    }

    @Test
    void deveCriarContaAposMultiplasColisoesReais() {
        when(numeroContaGenerator.gerar())
                .thenReturn(
                        "11111111",
                        "22222222",
                        "33333333",
                        "11111111",
                        "22222222",
                        "33333333",
                        "44444444"
                );

        ClienteResponseDTO primeiroCliente =
                clienteService.cadastrar(
                        criarClienteDTO(
                                "Primeiro Cliente",
                                "12345678901",
                                "primeiro@jumperguard.com"
                        )
                );

        ClienteResponseDTO segundoCliente =
                clienteService.cadastrar(
                        criarClienteDTO(
                                "Segundo Cliente",
                                "98765432100",
                                "segundo@jumperguard.com"
                        )
                );

        ClienteResponseDTO terceiroCliente =
                clienteService.cadastrar(
                        criarClienteDTO(
                                "Terceiro Cliente",
                                "11122233344",
                                "terceiro@jumperguard.com"
                        )
                );

        ClienteResponseDTO quartoCliente =
                clienteService.cadastrar(
                        criarClienteDTO(
                                "Quarto Cliente",
                                "55566677788",
                                "quarto@jumperguard.com"
                        )
                );

        assertThat(buscarConta(primeiroCliente.id()).getNumeroConta()).isEqualTo("11111111");
        assertThat(buscarConta(segundoCliente.id()).getNumeroConta()).isEqualTo("22222222");
        assertThat(buscarConta(terceiroCliente.id()).getNumeroConta()).isEqualTo("33333333");

        Conta quartaConta = buscarConta(quartoCliente.id());

        assertThat(quartaConta.getNumeroConta()).isEqualTo("44444444");

        validarContaDigital(quartaConta, quartoCliente.id());

        assertThat(clienteRepository.count()).isEqualTo(4);
        assertThat(contaRepository.count()).isEqualTo(4);
        assertThat(contaRepository.findAll())
                .extracting(Conta::getNumeroConta)
                .containsExactlyInAnyOrder(
                        "11111111",
                        "22222222",
                        "33333333",
                        "44444444"
                );

        verify(numeroContaGenerator, times(7)).gerar();
    }

    @Test
    void deveRealizarRollbackAoEsgotarTentativasComColisoesReais() {
        when(numeroContaGenerator.gerar()).thenReturn(NUMERO_CONTA_EXISTENTE);

        ClienteResponseDTO clienteExistente =
                clienteService.cadastrar(
                        criarClienteDTO(
                                "Cliente Existente",
                                "12345678901",
                                "existente@jumperguard.com"
                        )
                );

        Conta contaExistente = buscarConta(clienteExistente.id());

        clearInvocations(numeroContaGenerator);

        String cpfNovoCliente = "98765432100";
        String emailNovoCliente = "novo@jumperguard.com";

        assertThatThrownBy(() ->
                clienteService.cadastrar(
                        criarClienteDTO(
                                "Novo Cliente",
                                cpfNovoCliente,
                                emailNovoCliente
                        )
                )
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Não foi possível gerar um número de conta disponível.");

        verify(numeroContaGenerator, times(10)).gerar();

        assertThat(clienteRepository.existsByCpf(cpfNovoCliente)).isFalse();
        assertThat(clienteRepository.existsByEmail(emailNovoCliente)).isFalse();
        assertThat(clienteRepository.count()).isEqualTo(1);
        assertThat(contaRepository.count()).isEqualTo(1);

        Conta contaPreservada = buscarConta(clienteExistente.id());

        assertThat(contaPreservada.getId()).isEqualTo(contaExistente.getId());
        assertThat(contaPreservada.getNumeroConta()).isEqualTo(NUMERO_CONTA_EXISTENTE);

        validarContaDigital(contaPreservada, clienteExistente.id());
    }

    @Test
    void deveCriarContasComNumerosDistintosEmCadastrosConcorrentes()
            throws Exception {
        CyclicBarrier barreira = new CyclicBarrier(2);
        AtomicInteger chamadasGerador = new AtomicInteger(0);

        when(numeroContaGenerator.gerar())
                .thenAnswer(invocation -> {
                    int chamada = chamadasGerador.incrementAndGet();

                    if (chamada <= 2) {
                        barreira.await(20, TimeUnit.SECONDS);

                        return NUMERO_CONTA_EXISTENTE;
                    }

                    if (chamada == 3) {
                        return NUMERO_CONTA_ALTERNATIVO;
                    }

                    throw new IllegalStateException("Quantidade inesperada de tentativas.");
                });

        ClienteRequestDTO primeiroDTO = criarClienteDTO(
                "Cliente Concorrente A",
                "12345678901",
                "concorrente.a@jumperguard.com"
        );

        ClienteRequestDTO segundoDTO = criarClienteDTO(
                "Cliente Concorrente B",
                "98765432100",
                "concorrente.b@jumperguard.com"
        );

        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<ClienteResponseDTO> primeiroFuture =
                    executor.submit(() ->
                            clienteService.cadastrar(primeiroDTO)
                    );

            Future<ClienteResponseDTO> segundoFuture =
                    executor.submit(() ->
                            clienteService.cadastrar(segundoDTO)
                    );

            ClienteResponseDTO primeiroCliente = primeiroFuture.get(60, TimeUnit.SECONDS);
            ClienteResponseDTO segundoCliente = segundoFuture.get(60, TimeUnit.SECONDS);

            assertThat(primeiroCliente.id()).isNotEqualTo(segundoCliente.id());

            Conta primeiraConta = buscarConta(primeiroCliente.id());
            Conta segundaConta = buscarConta(segundoCliente.id());

            assertThat(primeiraConta.getId()).isNotEqualTo(segundaConta.getId());
            assertThat(primeiraConta.getNumeroConta()).isNotEqualTo(segundaConta.getNumeroConta());

            validarContaDigital(primeiraConta, primeiroCliente.id());
            validarContaDigital(segundaConta, segundoCliente.id()
            );

            assertThat(clienteRepository.count()).isEqualTo(2);
            assertThat(contaRepository.count()).isEqualTo(2);

            List<Conta> contas = contaRepository.findAll();

            assertThat(contas)
                    .extracting(Conta::getNumeroConta)
                    .containsExactlyInAnyOrder(
                            NUMERO_CONTA_EXISTENTE,
                            NUMERO_CONTA_ALTERNATIVO
                    );
            assertThat(chamadasGerador.get()).isEqualTo(3);

            verify(numeroContaGenerator, times(3)).gerar();

        } finally {
            executor.shutdownNow();

            assertThat(executor.awaitTermination(30, TimeUnit.SECONDS)).isTrue();
        }
    }

    private ClienteRequestDTO criarClienteDTO(String nome, String cpf, String email) {
        String telefone = String.format(
                "8999999%04d",
                contadorTelefones.incrementAndGet()
        );

        return new ClienteRequestDTO(
                nome,
                cpf,
                email,
                telefone,
                LocalDate.of(1998, 5, 15),
                "Teste@123",
                "Piauí, Brasil"
        );
    }

    private Conta buscarConta(UUID clienteId) {
        return contaRepository.findByClienteId(clienteId)
                .orElseThrow(() -> new AssertionError(
                        "Conta digital não encontrada para o cliente: "
                                + clienteId
                ));
    }

    private void validarContaDigital(Conta conta, UUID clienteId) {
        assertThat(conta.getId()).isNotNull();
        assertThat(conta.getNumeroConta()).matches("[0-9]{8}");
        assertThat(conta.getTipo()).isEqualTo(TipoConta.CONTA_DIGITAL);
        assertThat(conta.getStatus()).isEqualTo(StatusConta.ATIVA);
        assertThat(conta.getSaldo()).isEqualByComparingTo("0.00");
        assertThat(conta.getCliente().getId()).isEqualTo(clienteId);
        assertThat(conta.getDataCriacao()).isNotNull();
    }

    private void limparBanco() {
        contaRepository.deleteAll();
        clienteRepository.deleteAll();
    }
}
