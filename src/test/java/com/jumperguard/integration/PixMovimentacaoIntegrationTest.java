package com.jumperguard.integration;

import com.jumperguard.dto.*;
import com.jumperguard.exception.*;
import com.jumperguard.model.*;
import com.jumperguard.repository.ContaRepository;
import com.jumperguard.service.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
class PixMovimentacaoIntegrationTest {
    @Autowired ClienteService clienteService;
    @Autowired ContaRepository contaRepository;
    @Autowired ContaService contaService;
    @Autowired DepositoService depositoService;
    @Autowired PixService pixService;
    @Autowired MovimentacaoService movimentacaoService;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;
    @MockitoBean ClassificadorRisco classificador;
    private final List<UUID> clientes = new ArrayList<>();
    private final List<UUID> contas = new ArrayList<>();
    private UUID a, b;
    private static final String EMAIL_A = "pix.a@jumperguard.example";
    private static final String EMAIL_B = "pix.b@jumperguard.example";
    @BeforeEach void preparar() {
        when(classificador.classificar(any())).thenReturn(ClassificacaoRisco.BAIXO);
        a = criar("52998224725", EMAIL_A, "89999999991");
        b = criar("11144477735", EMAIL_B, "89999999992");
        depositoService.depositar(new DepositoRequestDTO(a, new BigDecimal("1000.00")));
        depositoService.depositar(new DepositoRequestDTO(b, new BigDecimal("500.00")));
    }
    private UUID criar(String cpf, String email, String telefone) {
        UUID cliente = clienteService.cadastrar(new ClienteRequestDTO("Cliente Pix Teste", cpf, email, telefone, LocalDate.of(1998,5,15), "Teste@123", "Teste")).id();
        clientes.add(cliente);
        UUID conta = contaRepository.findByClienteId(cliente).orElseThrow().getId();
        contas.add(conta); return conta;
    }
    @AfterEach void limpar() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            for (UUID conta : contas) jdbc.update("DELETE FROM movimentacoes WHERE conta_id = ?", conta);
            for (UUID conta : contas) jdbc.update("DELETE FROM transacoes_pix WHERE conta_origem_id = ? OR conta_destino_id = ?", conta, conta);
            for (UUID conta : contas) jdbc.update("DELETE FROM depositos WHERE conta_id = ?", conta);
            for (UUID conta : contas) jdbc.update("DELETE FROM contas WHERE id = ?", conta);
            for (UUID cliente : clientes) jdbc.update("DELETE FROM clientes WHERE id = ?", cliente);
        });
    }
    private PixResponseDTO solicitar(UUID origem, String email, String valor) {
        return pixService.solicitarPix(new PixRequestDTO(origem, TipoChavePix.EMAIL, email, new BigDecimal(valor), "Pix teste"));
    }
    private List<MovimentacaoResponseDTO> extrato(UUID conta) { return movimentacaoService.listar(conta, null, null, null); }
    private void saldo(UUID conta, String valor) { assertThat(contaService.buscarSaldo(conta).saldoDisponivel()).isEqualByComparingTo(valor); }
    private void intacto() { saldo(a,"1000.00"); saldo(b,"500.00"); assertThat(extrato(a)).hasSize(1); assertThat(extrato(b)).hasSize(1); }
    private String status(UUID pix) { return jdbc.queryForObject("SELECT status FROM transacoes_pix WHERE id = ?", String.class, pix); }
    private void verificarPar(UUID pix, UUID origem, UUID destino, String valor) {
        var saida = extrato(origem).stream().filter(m -> pix.equals(m.transacaoPixId())).toList();
        var entrada = extrato(destino).stream().filter(m -> pix.equals(m.transacaoPixId())).toList();
        assertThat(saida).hasSize(1); assertThat(entrada).hasSize(1);
        var s = saida.getFirst(); var e = entrada.getFirst();
        assertThat(s.tipo()).isEqualTo(TipoMovimentacao.PIX_ENVIADO);
        assertThat(e.tipo()).isEqualTo(TipoMovimentacao.PIX_RECEBIDO);
        assertThat(s.natureza()).isEqualTo(NaturezaMovimentacao.SAIDA);
        assertThat(e.natureza()).isEqualTo(NaturezaMovimentacao.ENTRADA);
        assertThat(s.valor()).isEqualByComparingTo(valor); assertThat(e.valor()).isEqualByComparingTo(valor);
        assertThat(s.dataHora()).isEqualTo(e.dataHora());
        assertThat(s.dataHora()).isEqualTo(jdbc.queryForObject("SELECT data_hora_confirmacao FROM transacoes_pix WHERE id = ?", java.time.LocalDateTime.class, pix));
    }
    @Test void solicitaBaixoRiscoSemImpacto() { assertThat(solicitar(a,EMAIL_B,"150.00").status()).isEqualTo(StatusPix.AGUARDANDO_CONFIRMACAO); intacto(); }
    @Test void altoRiscoEVerificacaoSemImpacto() {
        when(classificador.classificar(any())).thenReturn(ClassificacaoRisco.ALTO);
        var pix = solicitar(a,EMAIL_B,"150.00");
        assertThat(pix.status()).isEqualTo(StatusPix.AGUARDANDO_VERIFICACAO); intacto();
        assertThatThrownBy(() -> pixService.confirmarPix(pix.id())).isInstanceOf(PixEstadoInvalidoException.class);
        assertThat(pixService.verificarPix(pix.id(),new PixVerificacaoRequestDTO(DecisaoVerificacaoPix.APROVAR)).status()).isEqualTo(StatusPix.AGUARDANDO_CONFIRMACAO); intacto();
        pixService.confirmarPix(pix.id()); verificarPar(pix.id(),a,b,"150.00");
    }
    @Test void cancelaSemImpacto() {
        var pix = solicitar(a,EMAIL_B,"150.00");
        assertThat(pixService.cancelarPix(pix.id()).status()).isEqualTo(StatusPix.CANCELADA);
        assertThatThrownBy(() -> pixService.confirmarPix(pix.id())).isInstanceOf(PixEstadoInvalidoException.class); intacto();
    }
    @Test void confirmaEImpedeRepeticao() {
        var pix = solicitar(a,EMAIL_B,"150.00");
        assertThat(pixService.confirmarPix(pix.id()).status()).isEqualTo(StatusPix.CONCLUIDA);
        saldo(a,"850.00"); saldo(b,"650.00"); verificarPar(pix.id(),a,b,"150.00");
        assertThatThrownBy(() -> pixService.confirmarPix(pix.id())).isInstanceOf(PixEstadoInvalidoException.class);
        saldo(a,"850.00"); saldo(b,"650.00"); verificarPar(pix.id(),a,b,"150.00");
    }
    @Test void saldoInsuficienteNaConfirmacao() {
        var pix = solicitar(a,EMAIL_B,"900.00");
        var outro = solicitar(a,EMAIL_B,"200.00"); pixService.confirmarPix(outro.id());
        assertThatThrownBy(() -> pixService.confirmarPix(pix.id())).isInstanceOf(SaldoInsuficienteException.class);
        saldo(a,"800.00"); saldo(b,"700.00"); assertThat(status(pix.id())).isEqualTo("AGUARDANDO_CONFIRMACAO");
        assertThat(extrato(a)).hasSize(2); assertThat(extrato(b)).hasSize(2);
    }
    @Test void destinoInativoReverteDebito() {
        var pix = solicitar(a,EMAIL_B,"150.00");
        jdbc.update("UPDATE contas SET status = 'BLOQUEADA' WHERE id = ?",b);
        assertThatThrownBy(() -> pixService.confirmarPix(pix.id())).isInstanceOf(ContaInativaException.class);
        intacto(); assertThat(status(pix.id())).isEqualTo("AGUARDANDO_CONFIRMACAO");
    }
    @Test void falhaNaSegundaMovimentacaoReverteTudo() {
        var pix = solicitar(a,EMAIL_B,"150.00");
        String nome = "ck_pix_integracao_falha";
        jdbc.execute("ALTER TABLE movimentacoes ADD CONSTRAINT " + nome + " CHECK (transacao_pix_id IS DISTINCT FROM '" + pix.id() + "'::uuid OR tipo <> 'PIX_RECEBIDO')");
        try {
            assertThatThrownBy(() -> pixService.confirmarPix(pix.id())).isInstanceOf(RuntimeException.class);
            intacto(); assertThat(status(pix.id())).isEqualTo("AGUARDANDO_CONFIRMACAO");
        } finally { jdbc.execute("ALTER TABLE movimentacoes DROP CONSTRAINT " + nome); }
    }
    private List<Boolean> simultaneos(UUID p1, UUID p2) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch prontos = new CountDownLatch(2), inicio = new CountDownLatch(1);
        try {
            java.util.function.Function<UUID,Callable<Boolean>> tarefa = id -> () -> {
                prontos.countDown(); if (!inicio.await(10,TimeUnit.SECONDS)) throw new IllegalStateException("Timeout");
                try { pixService.confirmarPix(id); return true; } catch (PixEstadoInvalidoException e) { return false; }
            };
            var f1 = pool.submit(tarefa.apply(p1)); var f2 = pool.submit(tarefa.apply(p2));
            assertThat(prontos.await(10,TimeUnit.SECONDS)).isTrue(); inicio.countDown();
            return List.of(f1.get(30,TimeUnit.SECONDS),f2.get(30,TimeUnit.SECONDS));
        } finally { inicio.countDown(); pool.shutdownNow(); pool.awaitTermination(35,TimeUnit.SECONDS); }
    }
    @Test void confirmaMesmoPixSimultaneamente() throws Exception {
        var pix = solicitar(a,EMAIL_B,"150.00");
        assertThat(simultaneos(pix.id(),pix.id())).containsExactlyInAnyOrder(true,false);
        saldo(a,"850.00"); saldo(b,"650.00"); verificarPar(pix.id(),a,b,"150.00");
    }
    @Test void confirmaPixEmSentidosOpostos() throws Exception {
        var p1 = solicitar(a,EMAIL_B,"150.00"); var p2 = solicitar(b,EMAIL_A,"200.00");
        assertThat(simultaneos(p1.id(),p2.id())).containsExactly(true,true);
        saldo(a,"1050.00"); saldo(b,"450.00"); verificarPar(p1.id(),a,b,"150.00"); verificarPar(p2.id(),b,a,"200.00");
    }
}
