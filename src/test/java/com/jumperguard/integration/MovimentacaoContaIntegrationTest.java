package com.jumperguard.integration;

import com.jumperguard.dto.ClienteRequestDTO;
import com.jumperguard.dto.ClienteResponseDTO;
import com.jumperguard.exception.ContaInativaException;
import com.jumperguard.exception.SaldoInsuficienteException;
import com.jumperguard.exception.ValorMovimentacaoInvalidoException;
import com.jumperguard.model.Conta;
import com.jumperguard.model.StatusConta;
import com.jumperguard.repository.ClienteRepository;
import com.jumperguard.repository.ContaRepository;
import com.jumperguard.service.ClienteService;
import com.jumperguard.service.ContaService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class MovimentacaoContaIntegrationTest {
    private static final BigDecimal SALDO_ORIGEM = new BigDecimal("500.00");
    private static final BigDecimal SALDO_DESTINO = new BigDecimal("200.00");
    private static final String MENSAGEM_FALHA_SIMULADA = "Falha simulada durante a movimentação financeira.";
    private static final AtomicInteger contadorTelefones = new AtomicInteger(0);

    @Autowired
    private ContaService contaService;

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private ContaRepository contaRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    private UUID contaOrigemId;
    private UUID contaDestinoId;

    @BeforeEach
    void setUp() {
        limparBanco();

        transactionTemplate = new TransactionTemplate(transactionManager);
        contaOrigemId = cadastrarClienteComConta(
                "Cliente Origem",
                "12345678901",
                "origem.movimentacao@jumperguard.com"
        );

        contaDestinoId = cadastrarClienteComConta(
                "Cliente Destino",
                "98765432100",
                "destino.movimentacao@jumperguard.com"
        );

        definirSaldo(contaOrigemId, SALDO_ORIGEM);
        definirSaldo(contaDestinoId, SALDO_DESTINO);
    }

    @AfterEach
    void tearDown() {
        limparBanco();
    }

    @Test
    void deveCreditarSaldoNoBancoDeDados() {
        contaService.creditar(
                contaOrigemId,
                new BigDecimal("150.50")
        );

        verificarSaldo(contaOrigemId, "650.50");
        verificarSaldo(contaDestinoId, "200.00");
    }

    @Test
    void deveDebitarSaldoNoBancoDeDados() {
        contaService.debitar(
                contaOrigemId,
                new BigDecimal("125.75")
        );

        verificarSaldo(contaOrigemId, "374.25");
        verificarSaldo(contaDestinoId, "200.00");
    }

    @Test
    void devePermitirDebitoIntegralDoSaldo() {
        contaService.debitar(
                contaOrigemId,
                new BigDecimal("500.00")
        );

        verificarSaldo(contaOrigemId, "0.00");
        verificarSaldo(contaDestinoId, "200.00");
    }

    @Test
    void devePreservarSaldoQuandoDebitoForSuperiorAoDisponivel() {
        assertThatThrownBy(() ->
                contaService.debitar(
                        contaOrigemId,
                        new BigDecimal("500.01")
                )
        )
                .isInstanceOf(SaldoInsuficienteException.class)
                .hasMessage("Saldo insuficiente para realizar a operação.");

        verificarSaldo(contaOrigemId, "500.00");
        verificarSaldo(contaDestinoId, "200.00");
    }

    @ParameterizedTest
    @CsvSource({
            "true, BLOQUEADA",
            "false, BLOQUEADA",
            "true, ENCERRADA",
            "false, ENCERRADA"
    })
    void deveImpedirMovimentacaoEmContaInativa(boolean credito, StatusConta status) {
        definirStatus(contaOrigemId, status);

        assertThatThrownBy(() ->
                movimentar(
                        credito,
                        contaOrigemId,
                        new BigDecimal("100.00")
                )
        )
                .isInstanceOf(ContaInativaException.class)
                .hasMessage("A conta precisa estar ativa para realizar movimentações financeiras.");

        verificarSaldo(contaOrigemId, "500.00");
        verificarSaldo(contaDestinoId, "200.00");

        Conta contaAtualizada = buscarConta(contaOrigemId);

        assertThat(contaAtualizada.getStatus())
                .isEqualTo(status);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void devePreservarSaldoQuandoValorForInvalido(boolean credito) {
        assertThatThrownBy(() ->
                movimentar(
                        credito,
                        contaOrigemId,
                        new BigDecimal("10.001")
                )
        )
                .isInstanceOf(ValorMovimentacaoInvalidoException.class)
                .hasMessage("O valor da movimentação deve possuir no máximo duas casas decimais significativas.");

        verificarSaldo(contaOrigemId, "500.00");
        verificarSaldo(contaDestinoId, "200.00");
    }

    @Test
    void deveTransferirSaldoEntreContasNaMesmaTransacao() {
        BigDecimal valor = new BigDecimal("150.00");

        transactionTemplate.executeWithoutResult(status -> {
            contaService.debitar(contaOrigemId, valor);
            contaService.creditar(contaDestinoId, valor);

            contaRepository.flush();
        });

        verificarSaldo(contaOrigemId, "350.00");
        verificarSaldo(contaDestinoId, "350.00");

        verificarSaldoTotal("700.00");
    }

    @Test
    void deveRealizarRollbackQuandoOcorrerFalhaAposCredito() {
        assertThatThrownBy(() ->
                transactionTemplate.executeWithoutResult(status -> {
                    contaService.creditar(
                            contaOrigemId,
                            new BigDecimal("100.00")
                    );

                    contaRepository.flush();

                    verificarSaldo(contaOrigemId, "600.00");

                    throw new IllegalStateException(MENSAGEM_FALHA_SIMULADA);
                })
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(MENSAGEM_FALHA_SIMULADA);

        verificarSaldo(contaOrigemId, "500.00");
        verificarSaldo(contaDestinoId, "200.00");

        verificarSaldoTotal("700.00");
    }

    @Test
    void deveRealizarRollbackQuandoOcorrerFalhaAposDebito() {
        assertThatThrownBy(() ->
                transactionTemplate.executeWithoutResult(status -> {
                    contaService.debitar(
                            contaOrigemId,
                            new BigDecimal("100.00")
                    );

                    contaRepository.flush();

                    verificarSaldo(contaOrigemId, "400.00");

                    throw new IllegalStateException(MENSAGEM_FALHA_SIMULADA);
                })
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(MENSAGEM_FALHA_SIMULADA);

        verificarSaldo(contaOrigemId, "500.00");
        verificarSaldo(contaDestinoId, "200.00");

        verificarSaldoTotal("700.00");
    }

    @Test
    void deveReverterDebitoQuandoCreditoDeDestinoFalhar() {
        definirStatus(
                contaDestinoId,
                StatusConta.BLOQUEADA
        );

        BigDecimal valor = new BigDecimal("150.00");

        assertThatThrownBy(() ->
                transactionTemplate.executeWithoutResult(status -> {
                    contaService.debitar(
                            contaOrigemId,
                            valor
                    );

                    contaRepository.flush();

                    verificarSaldo(contaOrigemId, "350.00");

                    contaService.creditar(
                            contaDestinoId,
                            valor
                    );
                })
        )
                .isInstanceOf(ContaInativaException.class)
                .hasMessage("A conta precisa estar ativa para realizar movimentações financeiras.");

        verificarSaldo(contaOrigemId, "500.00");
        verificarSaldo(contaDestinoId, "200.00");

        verificarSaldoTotal("700.00");

        assertThat(buscarConta(contaDestinoId).getStatus())
                .isEqualTo(StatusConta.BLOQUEADA);
    }

    @Test
    void deveMovimentarContaPreviamenteCarregadaNaMesmaTransacao() {
        transactionTemplate.executeWithoutResult(status -> {
            Conta contaCarregada = buscarConta(contaOrigemId);

            assertThat(contaCarregada.getSaldo())
                    .isEqualByComparingTo("500.00");

            contaService.creditar(
                    contaOrigemId,
                    new BigDecimal("100.00")
            );

            assertThat(contaCarregada.getSaldo())
                    .isEqualByComparingTo("600.00");

            contaService.debitar(
                    contaOrigemId,
                    new BigDecimal("50.00")
            );

            assertThat(contaCarregada.getSaldo())
                    .isEqualByComparingTo("550.00");

            contaRepository.flush();
        });

        verificarSaldo(contaOrigemId, "550.00");
        verificarSaldo(contaDestinoId, "200.00");
    }

    @Test
    void devePersistirCreditoAteLimiteMaximoDoSaldo() {
        definirSaldo(
                contaOrigemId,
                new BigDecimal("99999999999999999.98")
        );

        contaService.creditar(
                contaOrigemId,
                new BigDecimal("0.01")
        );

        verificarSaldo(
                contaOrigemId,
                "99999999999999999.99"
        );

        verificarSaldo(contaDestinoId, "200.00");
    }

    @Test
    void devePreservarSaldoQuandoCreditoUltrapassarLimiteMaximo() {
        definirSaldo(
                contaOrigemId,
                new BigDecimal("99999999999999999.99")
        );

        assertThatThrownBy(() ->
                contaService.creditar(
                        contaOrigemId,
                        new BigDecimal("0.01")
                )
        )
                .isInstanceOf(ValorMovimentacaoInvalidoException.class)
                .hasMessage("A operação ultrapassa o limite de saldo suportado.");

        verificarSaldo(
                contaOrigemId,
                "99999999999999999.99"
        );

        verificarSaldo(contaDestinoId, "200.00");
    }

    private UUID cadastrarClienteComConta(String nome, String cpf, String email) {
        String telefone = String.format(
                "8999999%04d",
                contadorTelefones.incrementAndGet()
        );

        ClienteRequestDTO request = new ClienteRequestDTO(
                nome,
                cpf,
                email,
                telefone,
                LocalDate.of(1998, 5, 15),
                "Teste@123",
                "Piauí, Brasil"
        );

        ClienteResponseDTO cliente = clienteService.cadastrar(request);

        Conta conta = contaRepository
                .findByClienteId(cliente.id())
                .orElseThrow(() ->
                        new IllegalStateException("Conta digital de teste não encontrada.")
                );

        assertThat(conta.getStatus())
                .isEqualTo(StatusConta.ATIVA);
        assertThat(conta.getSaldo())
                .isEqualByComparingTo("0.00");

        return conta.getId();
    }

    private Conta buscarConta(UUID contaId) {
        return contaRepository.findById(contaId)
                .orElseThrow(() ->
                        new IllegalStateException("Conta de teste não encontrada.")
                );
    }

    private void definirSaldo(UUID contaId, BigDecimal saldo) {
        transactionTemplate.executeWithoutResult(status -> {
            Conta conta = buscarConta(contaId);

            conta.setSaldo(saldo);
            contaRepository.saveAndFlush(conta);
        });
    }

    private void definirStatus(UUID contaId, StatusConta statusConta) {
        transactionTemplate.executeWithoutResult(status -> {
            Conta conta = buscarConta(contaId);

            conta.setStatus(statusConta);
            contaRepository.saveAndFlush(conta);
        });
    }

    private void movimentar(boolean credito, UUID contaId, BigDecimal valor) {
        if (credito) {
            contaService.creditar(contaId, valor);
        } else {
            contaService.debitar(contaId, valor);
        }
    }

    private void verificarSaldo(UUID contaId, String saldoEsperado) {
        Conta conta = buscarConta(contaId);

        assertThat(conta.getSaldo())
                .isEqualByComparingTo(saldoEsperado);
    }

    private void verificarSaldoTotal(String totalEsperado) {
        BigDecimal saldoOrigem = buscarConta(contaOrigemId).getSaldo();
        BigDecimal saldoDestino = buscarConta(contaDestinoId).getSaldo();

        assertThat(saldoOrigem.add(saldoDestino))
                .isEqualByComparingTo(totalEsperado);
    }

    private void limparBanco() {
        contaRepository.deleteAll();
        clienteRepository.deleteAll();
    }
}
