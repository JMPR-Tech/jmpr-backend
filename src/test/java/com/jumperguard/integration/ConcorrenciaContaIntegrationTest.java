package com.jumperguard.integration;

import com.jumperguard.dto.ClienteRequestDTO;
import com.jumperguard.dto.ClienteResponseDTO;
import com.jumperguard.exception.SaldoInsuficienteException;
import com.jumperguard.model.Conta;
import com.jumperguard.repository.ClienteRepository;
import com.jumperguard.repository.ContaRepository;
import com.jumperguard.service.ClienteService;
import com.jumperguard.service.ContaService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class ConcorrenciaContaIntegrationTest {
    private static final int TIMEOUT_SEGUNDOS = 30;
    private static final String FALHA_SIMULADA = "Falha simulada durante a transação concorrente.";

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

    @Autowired
    private JdbcTemplate jdbcTemplate;
    private TransactionTemplate transactionTemplate;
    private UUID contaId;
    private ExecutorService executor;

    @BeforeEach
    void setUp() {
        verificarBancoDeTestes();

        limparBanco();

        transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.setTimeout(TIMEOUT_SEGUNDOS);
        executor = Executors.newFixedThreadPool(10);

        ClienteRequestDTO request = new ClienteRequestDTO(
                "Cliente Concorrencia",
                "12345678901",
                "concorrencia@jumperguard.com",
                "89999999999",
                LocalDate.of(1998, 5, 15),
                "Teste@123",
                "Piauí, Brasil"
        );

        ClienteResponseDTO cliente = clienteService.cadastrar(request);
        Conta conta = contaRepository
                .findByClienteId(cliente.id())
                .orElseThrow(() -> new IllegalStateException("Conta de teste não encontrada."));

        contaId = conta.getId();
        definirSaldo(new BigDecimal("100.00"));
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        if (executor != null) {
            executor.shutdownNow();
            boolean encerrado = executor.awaitTermination(60, TimeUnit.SECONDS);

            assertThat(encerrado)
                    .as("As threads devem ser encerradas antes da limpeza")
                    .isTrue();
        }

        verificarBancoDeTestes();
        limparBanco();
    }

    @Test
    void devePreservarDoisCreditosConcorrentes() throws Exception {
        executarSimultaneamente(List.of(() -> {
                    contaService.creditar(
                            contaId,
                            new BigDecimal("100.00")
                    );

                    return true;
                },
                () -> {
                    contaService.creditar(
                            contaId,
                            new BigDecimal("100.00")
                    );

                    return true;
                }
        ));

        verificarSaldo("300.00");
    }

    @Test
    void devePreservarMultiplosCreditosConcorrentes() throws Exception {
        List<Callable<Boolean>> operacoes = new ArrayList<>();

        for (int i = 0; i < 10; i++) {
            operacoes.add(() -> {
                contaService.creditar(
                        contaId,
                        new BigDecimal("10.00")
                );

                return true;
            });
        }

        List<Boolean> resultados = executarSimultaneamente(operacoes);

        assertThat(resultados)
                .hasSize(10)
                .containsOnly(true);

        verificarSaldo("200.00");
    }

    @Test
    void devePermitirDebitosConcorrentesComSaldoSuficiente() throws Exception {
        List<Boolean> resultados =
                executarSimultaneamente(List.of(
                        () -> tentarDebitar("30.00"),
                        () -> tentarDebitar("30.00")
                ));

        assertThat(resultados).containsExactly(true, true);

        verificarSaldo("40.00");
    }

    @Test
    void deveImpedirDebitosConcorrentesAcimaDoSaldo() throws Exception {
        List<Boolean> resultados =
                executarSimultaneamente(List.of(
                        () -> tentarDebitar("80.00"),
                        () -> tentarDebitar("80.00")
                ));

        assertThat(resultados).containsExactlyInAnyOrder(true, false);

        verificarSaldo("20.00");
    }

    @Test
    void devePreservarSaldoComCreditoEDebitoConcorrentes() throws Exception {
        List<Boolean> resultados =
                executarSimultaneamente(List.of(
                        () -> {
                            contaService.creditar(
                                    contaId,
                                    new BigDecimal("50.00")
                            );

                            return true;
                        },
                        () -> tentarDebitar("30.00")
                ));

        assertThat(resultados).containsExactly(true, true);

        verificarSaldo("120.00");
    }

    @Test
    void deveManterBloqueioAteCommitDaPrimeiraTransacao() throws Exception {
        CountDownLatch primeiraOperacaoExecutada = new CountDownLatch(1);
        CountDownLatch segundaTransacaoIniciada = new CountDownLatch(1);
        CountDownLatch liberarPrimeiraTransacao = new CountDownLatch(1);

        Future<?> primeira = executor.submit(() ->
                transactionTemplate.executeWithoutResult(status -> {

                    contaService.creditar(
                            contaId,
                            new BigDecimal("50.00")
                    );

                    contaRepository.flush();
                    primeiraOperacaoExecutada.countDown();
                    aguardar(liberarPrimeiraTransacao);
                })
        );

        Future<?> segunda = null;

        try {
            aguardar(primeiraOperacaoExecutada);

            segunda = executor.submit(() ->
                    transactionTemplate.executeWithoutResult(status -> {
                        segundaTransacaoIniciada.countDown();

                        contaService.creditar(
                                contaId,
                                new BigDecimal("30.00")
                        );
                    })
            );

            aguardar(segundaTransacaoIniciada);

            Future<?> segundaOperacao = segunda;

            assertThatThrownBy(() ->
                    segundaOperacao.get(500, TimeUnit.MILLISECONDS)
            ).isInstanceOf(TimeoutException.class);

        } finally {
            liberarPrimeiraTransacao.countDown();
        }

        primeira.get(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS);
        segunda.get(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS);

        verificarSaldo("180.00");
    }

    @Test
    void devePreservarSaldoQuandoTransacaoConcorrenteSofrerRollback() throws Exception {
        CountDownLatch primeiraOperacaoExecutada = new CountDownLatch(1);
        CountDownLatch segundaTransacaoIniciada = new CountDownLatch(1);
        CountDownLatch liberarRollback = new CountDownLatch(1);

        Future<Boolean> primeira = executor.submit(() -> {
            try {
                transactionTemplate.executeWithoutResult(status -> {
                    contaService.creditar(
                            contaId,
                            new BigDecimal("50.00")
                    );

                    contaRepository.flush();
                    primeiraOperacaoExecutada.countDown();

                    aguardar(liberarRollback);

                    throw new IllegalStateException(FALHA_SIMULADA);
                });

                return false;

            } catch (IllegalStateException ex) {
                if (!FALHA_SIMULADA.equals(ex.getMessage())) {
                    throw ex;
                }

                return true;
            }
        });

        Future<?> segunda = null;

        try {
            aguardar(primeiraOperacaoExecutada);

            segunda = executor.submit(() ->
                    transactionTemplate.executeWithoutResult(status -> {
                        segundaTransacaoIniciada.countDown();

                        contaService.creditar(
                                contaId,
                                new BigDecimal("30.00")
                        );
                    })
            );

            aguardar(segundaTransacaoIniciada);

            Future<?> segundaOperacao = segunda;

            assertThatThrownBy(() ->
                    segundaOperacao.get(
                            500,
                            TimeUnit.MILLISECONDS
                    )
            ).isInstanceOf(TimeoutException.class);

        } finally {
            liberarRollback.countDown();
        }

        assertThat(primeira.get(
                TIMEOUT_SEGUNDOS,
                TimeUnit.SECONDS
        )).isTrue();

        segunda.get(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS);

        verificarSaldo("130.00");
    }

    @Test
    void deveConsiderarSaldoAtualizadoQuandoContaFoiCarregadaAnteriormente() throws Exception {
        CountDownLatch contaCarregada = new CountDownLatch(1);
        CountDownLatch primeiroDebitoConfirmado = new CountDownLatch(1);

        Future<Boolean> segundaTransacao =
                executor.submit(() -> {
                    try {
                        transactionTemplate.executeWithoutResult(status -> {
                            Conta contaAnterior = buscarConta();

                            assertThat(contaAnterior.getSaldo())
                                    .isEqualByComparingTo("100.00");

                            contaCarregada.countDown();
                            aguardar(primeiroDebitoConfirmado);

                            contaService.debitar(
                                    contaId,
                                    new BigDecimal("80.00")
                            );
                        });

                        return true;

                    } catch (SaldoInsuficienteException ex) {
                        return false;
                    }
                });

        try {
            aguardar(contaCarregada);

            contaService.debitar(
                    contaId,
                    new BigDecimal("80.00")
            );

            verificarSaldo("20.00");

        } finally {
            primeiroDebitoConfirmado.countDown();
        }

        boolean segundoDebitoAprovado = segundaTransacao.get(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS);

        assertThat(segundoDebitoAprovado)
                .as("O segundo débito deve considerar o saldo atualizado")
                .isFalse();

        verificarSaldo("20.00");
    }

    private <T> List<T> executarSimultaneamente(List<Callable<T>> operacoes) throws Exception {
        CyclicBarrier barreira = new CyclicBarrier(operacoes.size());
        List<Future<T>> futures = new ArrayList<>();

        for (Callable<T> operacao : operacoes) {
            futures.add(executor.submit(() -> {
                barreira.await(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS);

                return operacao.call();
            }));
        }

        List<T> resultados = new ArrayList<>();

        for (Future<T> future : futures) {
            resultados.add(future.get(60, TimeUnit.SECONDS));
        }

        return resultados;
    }

    private boolean tentarDebitar(String valor) {
        try {
            contaService.debitar(
                    contaId,
                    new BigDecimal(valor)
            );

            return true;

        } catch (SaldoInsuficienteException ex) {
            return false;
        }
    }

    private void aguardar(CountDownLatch latch) {
        try {
            boolean liberado = latch.await(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS);

            if (!liberado) {
                throw new IllegalStateException("Tempo limite de sincronização excedido.");
            }

        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();

            throw new IllegalStateException("Thread de teste interrompida.", ex);
        }
    }

    private Conta buscarConta() {
        return contaRepository.findById(contaId)
                .orElseThrow(() -> new IllegalStateException("Conta de teste não encontrada."));
    }

    private void definirSaldo(BigDecimal saldo) {
        transactionTemplate.executeWithoutResult(status -> {
            Conta conta = buscarConta();
            conta.setSaldo(saldo);

            contaRepository.saveAndFlush(conta);
        });
    }

    private void verificarSaldo(String saldoEsperado) {
        Conta conta = buscarConta();

        assertThat(conta.getSaldo())
                .isEqualByComparingTo(saldoEsperado);
    }

    private void verificarBancoDeTestes() {
        String bancoAtual = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertThat(bancoAtual)
                .as("Os testes devem utilizar exclusivamente jumperguard_test")
                .isEqualTo("jumperguard_test");
    }

    private void limparBanco() {
        contaRepository.deleteAll();
        clienteRepository.deleteAll();
    }
}
