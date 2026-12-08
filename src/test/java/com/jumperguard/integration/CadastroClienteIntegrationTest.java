package com.jumperguard.integration;

import com.jumperguard.exception.ContaJaExistenteException;
import com.jumperguard.model.Cliente;
import com.jumperguard.model.Conta;
import com.jumperguard.model.StatusConta;
import com.jumperguard.model.TipoConta;
import com.jumperguard.repository.ClienteRepository;
import com.jumperguard.repository.ContaRepository;
import com.jumperguard.service.ContaService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CadastroClienteIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private ContaRepository contaRepository;

    @MockitoSpyBean
    private ContaService contaService;

    private static final String CPF = "12345678901";
    private static final String EMAIL = "cadastro.integracao@jumperguard.com";
    private static final String NOME = "Cliente Teste Cadastro";

    private static final String CLIENTE_JSON = """
            {
                "nomeCompleto": "Cliente Teste Cadastro",
                "cpf": "12345678901",
                "email": "cadastro.integracao@jumperguard.com",
                "telefone": "89999999999",
                "dataNascimento": "1998-05-15",
                "senha": "Teste@123",
                "endereco": "Piaui, Brasil"
            }
            """;

    @BeforeEach
    void setUp() {
        limparBanco();
    }

    @AfterEach
    void tearDown() {
        limparBanco();
    }

    private void limparBanco() {
        contaRepository.deleteAll();
        clienteRepository.deleteAll();
    }

    private void cadastrarCliente() throws Exception {
        mockMvc.perform(post("/api/cliente")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLIENTE_JSON))
                .andExpect(status().isCreated());
    }

    private Cliente buscarClienteCadastrado() {
        return clienteRepository.findAll()
                .stream()
                .filter(cliente -> CPF.equals(cliente.getCpf()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "O cliente não foi persistido."
                ));
    }

    @Test
    @DisplayName("Deve cadastrar cliente e retornar HTTP 201")
    void deveCadastrarClienteComSucesso() throws Exception {
        mockMvc.perform(post("/api/cliente")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLIENTE_JSON))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.nomeCompleto").value(NOME))
                .andExpect(jsonPath("$.cpf").value(CPF))
                .andExpect(jsonPath("$.email").value(EMAIL))
                .andExpect(jsonPath("$.dataCriacao").isNotEmpty())
                .andExpect(jsonPath("$.senha").doesNotExist());

        assertThat(clienteRepository.count()).isEqualTo(1);

        Cliente cliente = buscarClienteCadastrado();

        assertThat(cliente.getId()).isNotNull();
        assertThat(cliente.getNomeCompleto()).isEqualTo(NOME);
        assertThat(cliente.getCpf()).isEqualTo(CPF);
        assertThat(cliente.getEmail()).isEqualTo(EMAIL);
        assertThat(cliente.getSenha()).isNotEqualTo("Teste@123");
    }

    @Test
    @DisplayName("Deve criar automaticamente uma conta digital para o cliente")
    void deveCriarContaDigitalAutomaticamente() throws Exception {
        cadastrarCliente();

        Cliente cliente = buscarClienteCadastrado();

        Conta conta = contaRepository.findByClienteId(cliente.getId())
                .orElseThrow(() -> new IllegalStateException("A conta digital não foi criada."));

        assertThat(conta.getId()).isNotNull();
        assertThat(conta.getNumeroConta()).isNotBlank().matches("\\d{8}");
        assertThat(conta.getTipo()).isEqualTo(TipoConta.CONTA_DIGITAL);
        assertThat(conta.getStatus()).isEqualTo(StatusConta.ATIVA);
        assertThat(conta.getSaldo()).isEqualByComparingTo(new BigDecimal("0.00"));
        assertThat(conta.getCliente().getId()).isEqualTo(cliente.getId());
        assertThat(conta.getDataCriacao()).isNotNull();

        assertThat(contaRepository.count()).isEqualTo(1);
        assertThat(clienteRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Deve rejeitar cadastro duplicado sem criar outra conta")
    void deveRejeitarCadastroDuplicado() throws Exception {
        cadastrarCliente();

        Cliente cliente = buscarClienteCadastrado();

        UUID contaIdOriginal = contaRepository
                .findByClienteId(cliente.getId())
                .orElseThrow()
                .getId();

        mockMvc.perform(post("/api/cliente")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLIENTE_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem")
                        .value("CPF já cadastrado."))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());

        assertThat(clienteRepository.count()).isEqualTo(1);
        assertThat(contaRepository.count()).isEqualTo(1);

        Conta conta = contaRepository
                .findByClienteId(cliente.getId())
                .orElseThrow();

        assertThat(conta.getId()).isEqualTo(contaIdOriginal);
    }

    @Test
    @DisplayName("Deve impedir a criação de uma segunda conta para o mesmo cliente")
    void deveImpedirSegundaContaParaMesmoCliente() throws Exception {
        cadastrarCliente();

        Cliente cliente = buscarClienteCadastrado();

        UUID contaIdOriginal = contaRepository
                .findByClienteId(cliente.getId())
                .orElseThrow()
                .getId();

        assertThatThrownBy(() -> contaService.criarConta(cliente))
                .isInstanceOf(ContaJaExistenteException.class)
                .hasMessage("O cliente já possui uma conta digital.");

        assertThat(contaRepository.count()).isEqualTo(1);
        assertThat(clienteRepository.count()).isEqualTo(1);

        Conta conta = contaRepository
                .findByClienteId(cliente.getId())
                .orElseThrow();

        assertThat(conta.getId()).isEqualTo(contaIdOriginal);
    }

    @Test
    @DisplayName("Deve desfazer o cadastro quando ocorrer falha na criação da conta")
    void deveRealizarRollbackQuandoFalharCriacaoDaConta() throws Exception {
        doAnswer(invocation -> {
            Cliente cliente = invocation.getArgument(0);
            assertThat(cliente.getId()).isNotNull();

            Conta conta = (Conta) invocation.callRealMethod();
            contaRepository.flush();

            assertThat(conta.getId()).isNotNull();
            assertThat(clienteRepository.existsByCpf(CPF)).isTrue();
            assertThat(contaRepository.existsById(conta.getId())).isTrue();

            throw new IllegalStateException("Falha simulada durante a criação da conta digital.");
        }).when(contaService).criarConta(any(Cliente.class));

        mockMvc.perform(post("/api/cliente")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLIENTE_JSON))
                .andExpect(status().isInternalServerError());

        assertThat(clienteRepository.existsByCpf(CPF)).isFalse();
        assertThat(clienteRepository.existsByEmail(EMAIL)).isFalse();
        assertThat(clienteRepository.count()).isZero();
        assertThat(contaRepository.count()).isZero();
    }
}
