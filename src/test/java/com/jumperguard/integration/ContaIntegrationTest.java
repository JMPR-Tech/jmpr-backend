package com.jumperguard.integration;

import com.jumperguard.dto.ClienteRequestDTO;
import com.jumperguard.dto.ClienteResponseDTO;
import com.jumperguard.model.Conta;
import com.jumperguard.repository.ClienteRepository;
import com.jumperguard.repository.ContaRepository;
import com.jumperguard.service.ClienteService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ContaIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private ContaRepository contaRepository;

    private UUID clienteId;
    private UUID contaId;
    private Conta conta;

    private static final UUID CONTA_INEXISTENTE = UUID.fromString("00000000-0000-0000-0000-000000000000");

    @BeforeEach
    void setUp() {
        limparBanco();

        ClienteRequestDTO requestDTO = new ClienteRequestDTO(
                "Cliente Teste Integracao",
                "12345678901",
                "integracao@jumperguard.com",
                "89999999999",
                LocalDate.of(1998, 5, 15),
                "Teste@123",
                "Piaui, Brasil"
        );

        ClienteResponseDTO cliente = clienteService.cadastrar(requestDTO);

        clienteId = cliente.id();
        conta = contaRepository.findByClienteId(clienteId)
                .orElseThrow(() -> new IllegalStateException("A conta digital não foi criada automaticamente."));
        contaId = conta.getId();
    }

    @AfterEach
    void tearDown() {
        limparBanco();
    }

    private void limparBanco() {
        contaRepository.deleteAll();
        clienteRepository.deleteAll();
    }

    @Test
    @DisplayName("Deve retornar os dados de uma conta existente")
    void deveConsultarContaExistente() throws Exception {
        mockMvc.perform(get("/api/contas/{id}", contaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id")
                        .value(contaId.toString()))
                .andExpect(jsonPath("$.numeroConta")
                        .value(conta.getNumeroConta()))
                .andExpect(jsonPath("$.tipo")
                        .value("CONTA_DIGITAL"))
                .andExpect(jsonPath("$.status")
                        .value("ATIVA"))
                .andExpect(jsonPath("$.clienteId")
                        .value(clienteId.toString()))
                .andExpect(jsonPath("$.nomeCliente")
                        .value("Cliente Teste Integracao"))
                .andExpect(jsonPath("$.dataCriacao").isNotEmpty())
                .andExpect(jsonPath("$.saldo").doesNotExist())
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.cpf").doesNotExist())
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.telefone").doesNotExist())
                .andExpect(jsonPath("$.endereco").doesNotExist());
    }

    @Test
    @DisplayName("Deve retornar o saldo inicial da conta digital")
    void deveConsultarSaldoDisponivel() throws Exception {
        mockMvc.perform(get("/api/contas/{id}/saldo", contaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contaId")
                        .value(contaId.toString()))
                .andExpect(jsonPath("$.saldoDisponivel")
                        .value(0.0))
                .andExpect(jsonPath("$.numeroConta").doesNotExist())
                .andExpect(jsonPath("$.clienteId").doesNotExist())
                .andExpect(jsonPath("$.nomeCliente").doesNotExist());
    }

    @Test
    @DisplayName("Deve retornar 404 ao consultar conta inexistente")
    void deveRetornar404AoConsultarContaInexistente() throws Exception {
        mockMvc.perform(get("/api/contas/{id}", CONTA_INEXISTENTE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem")
                        .value("Conta não encontrada."))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    @DisplayName("Deve retornar 404 ao consultar saldo de conta inexistente")
    void deveRetornar404AoConsultarSaldoInexistente() throws Exception {
        mockMvc.perform(get("/api/contas/{id}/saldo", CONTA_INEXISTENTE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem")
                        .value("Conta não encontrada."))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    @DisplayName("Deve retornar 400 ao consultar conta com UUID inválido")
    void deveRetornar400AoConsultarContaComUuidInvalido() throws Exception {
        mockMvc.perform(get("/api/contas/{id}", "123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem")
                        .value("O parâmetro 'id' possui um formato inválido."))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }

    @Test
    @DisplayName("Deve retornar 400 ao consultar saldo com UUID inválido")
    void deveRetornar400AoConsultarSaldoComUuidInvalido() throws Exception {
        mockMvc.perform(get("/api/contas/{id}/saldo", "123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem")
                        .value("O parâmetro 'id' possui um formato inválido."))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
    }
}
