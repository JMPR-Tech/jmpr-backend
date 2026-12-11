package com.jumperguard.integration;

import com.jumperguard.controller.DepositoController;
import com.jumperguard.dto.ClienteRequestDTO;
import com.jumperguard.dto.ClienteResponseDTO;
import com.jumperguard.dto.DepositoRequestDTO;
import com.jumperguard.dto.DepositoResponseDTO;
import com.jumperguard.dto.MovimentacaoResponseDTO;
import com.jumperguard.exception.ContaInativaException;
import com.jumperguard.exception.ContaNaoEncontradaException;
import com.jumperguard.exception.GlobalExceptionHandler;
import com.jumperguard.exception.ValorMovimentacaoInvalidoException;
import com.jumperguard.model.Conta;
import com.jumperguard.model.NaturezaMovimentacao;
import com.jumperguard.model.StatusConta;
import com.jumperguard.model.StatusDeposito;
import com.jumperguard.model.TipoMovimentacao;
import com.jumperguard.repository.ContaRepository;
import com.jumperguard.repository.DepositoRepository;
import com.jumperguard.repository.MovimentacaoRepository;
import com.jumperguard.service.ClienteService;
import com.jumperguard.service.DepositoService;
import com.jumperguard.service.MovimentacaoService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class DepositoMovimentacaoIntegrationTest {
    private static final String ENDPOINT = "/api/depositos";
    private static final String CONSTRAINT_TESTE = "ck_movimentacao_falha_teste";

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private DepositoService depositoService;

    @Autowired
    private MovimentacaoService movimentacaoService;

    @Autowired
    private ContaRepository contaRepository;

    @Autowired
    private DepositoRepository depositoRepository;

    @Autowired
    private MovimentacaoRepository movimentacaoRepository;

    @Autowired
    private DepositoController depositoController;

    @Autowired
    private GlobalExceptionHandler globalExceptionHandler;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private TransactionTemplate transactionTemplate;

    private MockMvc mockMvc;

    private UUID clienteId;
    private UUID contaId;

    @BeforeEach
    void setUp() {
        transactionTemplate = new TransactionTemplate(transactionManager);

        mockMvc = MockMvcBuilders
                .standaloneSetup(depositoController)
                .setControllerAdvice(globalExceptionHandler)
                .build();

        ClienteRequestDTO request = new ClienteRequestDTO(
                "Cliente Integração Depósito",
                "52998224725",
                "integracao.deposito@jumperguard.com",
                "89999999999",
                LocalDate.of(1998, 5, 15),
                "Teste@123",
                "Endereço de teste"
        );

        ClienteResponseDTO cliente = clienteService.cadastrar(request);

        clienteId = cliente.id();
        contaId = contaRepository
                .findByClienteId(clienteId)
                .map(Conta::getId)
                .orElseThrow();

        verificarSaldo("0.00");

        assertThat(listarMovimentacoes()).isEmpty();
        assertThat(depositoRepository.findByContaId(contaId)).isEmpty();
    }

    @AfterEach
    void tearDown() {
        if (clienteId == null) {
            return;
        }

        transactionTemplate.executeWithoutResult(status -> {
            if (contaId != null) {
                jdbcTemplate.update("DELETE FROM movimentacoes WHERE conta_id = ?", contaId);
                jdbcTemplate.update("DELETE FROM depositos WHERE conta_id = ?", contaId);
                jdbcTemplate.update("DELETE FROM contas WHERE id = ?", contaId);
            }

            jdbcTemplate.update("DELETE FROM clientes WHERE id = ?", clienteId);
        });
    }

    @Test
    void deveRegistrarUmaMovimentacaoAoConcluirDeposito() {
        DepositoResponseDTO deposito = realizarDeposito("150.50");

        assertThat(deposito.id()).isNotNull();
        assertThat(deposito.status()).isEqualTo(StatusDeposito.CONCLUIDO);
        assertThat(depositoRepository.findByContaId(contaId)).hasSize(1);
        assertThat(listarMovimentacoes()).hasSize(1);

        verificarSaldo("150.50");
    }

    @Test
    void deveRegistrarMovimentacaoComDadosCorrespondentesAoDeposito() {
        DepositoResponseDTO deposito = realizarDeposito("250.75");
        List<MovimentacaoResponseDTO> movimentacoes = listarMovimentacoes();

        assertThat(movimentacoes).hasSize(1);

        MovimentacaoResponseDTO movimentacao = movimentacoes.get(0);
        DepositoResponseDTO depositoPersistido = depositoService.buscarPorId(deposito.id());

        assertThat(movimentacao.id()).isNotNull();
        assertThat(movimentacao.transacaoPixId()).isNull();
        assertThat(movimentacao.contaId()).isEqualTo(depositoPersistido.contaId());
        assertThat(movimentacao.tipo()).isEqualTo(TipoMovimentacao.DEPOSITO);
        assertThat(movimentacao.natureza()).isEqualTo(NaturezaMovimentacao.ENTRADA);
        assertThat(movimentacao.descricao()).isEqualTo("Depósito realizado");
        assertThat(movimentacao.valor()).isEqualByComparingTo(depositoPersistido.valor());
        assertThat(movimentacao.dataHora()).isEqualTo(depositoPersistido.dataHora());

        verificarSaldo("250.75");
    }

    @Test
    void deveManterSaldoEExtratoConsistentesAposDepositosSucessivos() {
        realizarDeposito("100.00");
        realizarDeposito("250.50");
        realizarDeposito("49.50");

        List<MovimentacaoResponseDTO> movimentacoes = listarMovimentacoes();

        assertThat(movimentacoes).hasSize(3);
        assertThat(depositoRepository.findByContaId(contaId)).hasSize(3);
        assertThat(movimentacoes).allSatisfy(movimentacao -> {
            assertThat(movimentacao.contaId()).isEqualTo(contaId);
            assertThat(movimentacao.tipo()).isEqualTo(TipoMovimentacao.DEPOSITO);
            assertThat(movimentacao.natureza()).isEqualTo(NaturezaMovimentacao.ENTRADA);
            assertThat(movimentacao.transacaoPixId()).isNull();
        });

        BigDecimal totalMovimentacoes = movimentacoes
                .stream()
                .map(MovimentacaoResponseDTO::valor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertThat(totalMovimentacoes).isEqualByComparingTo("400.00");

        verificarSaldo("400.00");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "0.00",
            "-10.00",
            "10.001",
            "100000000000000000.00"
    })
    void naoDeveRegistrarDepositoOuMovimentacaoComValorInvalido(String valor) {
        assertThatThrownBy(() -> realizarDeposito(valor))
                .isInstanceOf(ValorMovimentacaoInvalidoException.class);

        verificarAusenciaDeOperacoes();
    }

    @Test
    void naoDeveRegistrarMovimentacaoParaContaInexistente() {
        UUID contaInexistente = UUID.randomUUID();

        long quantidadeDepositosAntes = depositoRepository.count();
        long quantidadeMovimentacoesAntes = movimentacaoRepository.count();

        assertThatThrownBy(() ->
                depositoService.depositar(
                        new DepositoRequestDTO(
                                contaInexistente,
                                new BigDecimal("100.00")
                        )
                )
        ).isInstanceOf(ContaNaoEncontradaException.class);

        assertThat(depositoRepository.count()).isEqualTo(quantidadeDepositosAntes);
        assertThat(movimentacaoRepository.count()).isEqualTo(quantidadeMovimentacoesAntes);

        verificarAusenciaDeOperacoes();
    }

    @ParameterizedTest
    @EnumSource(value = StatusConta.class, names = {"BLOQUEADA", "ENCERRADA"})
    void naoDeveRegistrarDepositoEmContaInativa(StatusConta statusConta) {
        transactionTemplate.executeWithoutResult(status -> {
            Conta conta = contaRepository
                    .findById(contaId)
                    .orElseThrow();

            conta.setStatus(statusConta);
            contaRepository.saveAndFlush(conta);
        });

        assertThatThrownBy(() -> realizarDeposito("100.00"))
                .isInstanceOf(ContaInativaException.class);

        verificarAusenciaDeOperacoes();

        assertThat(contaRepository.findById(contaId)
                .orElseThrow()
                .getStatus())
                .isEqualTo(statusConta);
    }

    @Test
    void deveReverterSaldoEDepositoQuandoRegistroDaMovimentacaoFalhar() {
        realizarDeposito("200.00");
        verificarSaldo("200.00");
        assertThat(listarMovimentacoes()).hasSize(1);
        criarRestricaoDeFalha();

        try {
            assertThatThrownBy(() -> realizarDeposito("100.00"))
                    .isInstanceOf(RuntimeException.class)
                    .hasStackTraceContaining(CONSTRAINT_TESTE);

            verificarSaldo("200.00");

            assertThat(depositoRepository.findByContaId(contaId)).hasSize(1);
            assertThat(listarMovimentacoes()).hasSize(1);
            assertThat(listarMovimentacoes().get(0).valor())
                    .isEqualByComparingTo("200.00");

        } finally {
            removerRestricaoDeFalha();
        }
    }

    @Test
    void deveImpedirRegistroDeMovimentacaoForaDeUmaTransacao() {
        assertThatThrownBy(() ->
                movimentacaoService.registrar(
                        contaId,
                        TipoMovimentacao.DEPOSITO,
                        "Movimentação sem transação",
                        new BigDecimal("100.00"),
                        LocalDateTime.now()
                )
        ).isInstanceOf(IllegalTransactionStateException.class);

        verificarAusenciaDeOperacoes();
    }

    @Test
    void deveRetornar500SemExporDetalhesInternosQuandoPersistenciaFalhar() throws Exception {
        criarRestricaoDeFalha();

        try {
            String corpo = """
                    {
                        "contaId": "%s",
                        "valor": 100.00
                    }
                    """.formatted(contaId);

            mockMvc.perform(post(ENDPOINT).contentType(MediaType.APPLICATION_JSON).content(corpo))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.mensagem").value(
                            "Ocorreu um erro interno no servidor. " +
                                    "Tente novamente mais tarde."
                    ))
                    .andExpect(jsonPath("$.timestamp").exists())
                    .andExpect(jsonPath("$.trace").doesNotExist())
                    .andExpect(jsonPath("$.exception").doesNotExist());

            verificarAusenciaDeOperacoes();

        } finally {
            removerRestricaoDeFalha();
        }
    }

    private DepositoResponseDTO realizarDeposito(String valor) {
        return depositoService.depositar(new DepositoRequestDTO(contaId, new BigDecimal(valor)));
    }

    private List<MovimentacaoResponseDTO> listarMovimentacoes() {
        return movimentacaoService.listar(contaId, null, null, null);
    }

    private void verificarSaldo(String saldoEsperado) {
        Conta conta = contaRepository
                .findById(contaId)
                .orElseThrow();

        assertThat(conta.getSaldo()).isEqualByComparingTo(saldoEsperado);
    }

    private void verificarAusenciaDeOperacoes() {
        verificarSaldo("0.00");

        assertThat(depositoRepository.findByContaId(contaId)).isEmpty();
        assertThat(listarMovimentacoes()).isEmpty();
    }

    private void criarRestricaoDeFalha() {
        jdbcTemplate.execute("""
                ALTER TABLE movimentacoes
                ADD CONSTRAINT %s
                CHECK (conta_id <> '%s'::uuid)
                NOT VALID
                """.formatted(CONSTRAINT_TESTE, contaId));
    }

    private void removerRestricaoDeFalha() {
        jdbcTemplate.execute("""
                ALTER TABLE movimentacoes
                DROP CONSTRAINT IF EXISTS %s
                """.formatted(CONSTRAINT_TESTE));
    }
}
