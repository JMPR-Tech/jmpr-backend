package com.jumperguard.integration;

import com.jumperguard.controller.MovimentacaoController;
import com.jumperguard.dto.ClienteRequestDTO;
import com.jumperguard.dto.ClienteResponseDTO;
import com.jumperguard.exception.GlobalExceptionHandler;
import com.jumperguard.model.Conta;
import com.jumperguard.model.TransacaoPix;
import com.jumperguard.model.StatusPix;
import com.jumperguard.model.ClassificacaoRisco;
import com.jumperguard.model.TipoChavePix;
import com.jumperguard.model.TipoMovimentacao;
import com.jumperguard.repository.ContaRepository;
import com.jumperguard.repository.MovimentacaoRepository;
import com.jumperguard.service.ClienteService;
import com.jumperguard.service.MovimentacaoService;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MovimentacaoIntegrationTest {
    private static final String ENDPOINT = "/api/movimentacoes";

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private ContaRepository contaRepository;

    @Autowired
    private MovimentacaoRepository movimentacaoRepository;

    @Autowired
    private MovimentacaoService movimentacaoService;

    @Autowired
    private MovimentacaoController movimentacaoController;

    @Autowired
    private GlobalExceptionHandler globalExceptionHandler;

    @Autowired
    private EntityManager entityManager;

    private MockMvc mockMvc;

    private UUID contaA;
    private UUID contaB;
    private UUID contaC;

    private UUID movimentacaoId;

    @BeforeEach
    void configurar() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(movimentacaoController)
                .setControllerAdvice(globalExceptionHandler)
                .build();

        contaA = criarConta(
                "Cliente Extrato A",
                "52998224725",
                "extrato.teste.a@example.com"
        );

        contaB = criarConta(
                "Cliente Extrato B",
                "11144477735",
                "extrato.teste.b@example.com"
        );

        contaC = criarConta(
                "Cliente Extrato C",
                "12345678909",
                "extrato.teste.c@example.com"
        );

        registrar(contaA, TipoMovimentacao.DEPOSITO, "Depósito A", "1000.00",
                LocalDateTime.of(2026, 12, 1, 9, 0));
        registrar(contaB, TipoMovimentacao.DEPOSITO, "Depósito B", "500.00",
                LocalDateTime.of(2026, 12, 2, 8, 30));
        registrarPix(contaA, contaB, "Pix enviado A", "150.00",
                LocalDateTime.of(2026, 12, 3, 10, 30));
        registrarPix(contaB, contaA, "Pix recebido A", "200.00",
                LocalDateTime.of(2026, 12, 5, 23, 59, 59));
        registrarPix(contaA, contaB, "Pix enviado A mais recente", "200.00",
                LocalDateTime.of(2026, 12, 8, 16, 45));

        entityManager.flush();
        entityManager.clear();

        movimentacaoId = movimentacaoService.listar(
                contaA,
                TipoMovimentacao.DEPOSITO,
                null,
                null
        ).get(0).id();
    }

    private UUID criarConta(String nome, String cpf, String email) {
        ClienteRequestDTO request = new ClienteRequestDTO(
                nome,
                cpf,
                email,
                "11999999999",
                LocalDate.of(1995, 5, 10),
                "SenhaTeste123",
                "Endereço de teste"
        );

        ClienteResponseDTO cliente =
                clienteService.cadastrar(request);

        entityManager.flush();

        return contaRepository.findByClienteId(cliente.id())
                .map(Conta::getId)
                .orElseThrow();
    }

    private void registrar(UUID contaId, TipoMovimentacao tipo, String descricao, String valor, LocalDateTime dataHora) {
        movimentacaoService.registrar(
                contaId,
                tipo,
                descricao,
                new BigDecimal(valor),
                dataHora
        );
    }

    private void registrarPix(UUID origem, UUID destino, String descricao, String valor, LocalDateTime dataHora) {
        TransacaoPix pix = new TransacaoPix();
        pix.setContaOrigem(contaRepository.findById(origem).orElseThrow());
        pix.setContaDestino(contaRepository.findById(destino).orElseThrow());
        pix.setValor(new BigDecimal(valor));
        pix.setDescricao(descricao);
        pix.setStatus(StatusPix.CONCLUIDA);
        pix.setClassificacaoRisco(ClassificacaoRisco.BAIXO);
        pix.setTipoChavePix(TipoChavePix.CPF);
        pix.setChavePixMascarada("***.***.***-**");
        pix.setDataHoraSolicitacao(dataHora.minusMinutes(1));
        pix.setDataHoraConfirmacao(dataHora);
        entityManager.persist(pix);
        movimentacaoService.registrarPix(pix);
    }

    @Test
    void deveConsultarPixComMesmoVinculoNasDuasContas() {
        var enviada = movimentacaoService.listar(contaA, TipoMovimentacao.PIX_ENVIADO, null, null).get(0);
        var recebida = movimentacaoService.listar(contaB, TipoMovimentacao.PIX_RECEBIDO, null, null).get(0);
        org.junit.jupiter.api.Assertions.assertNotNull(enviada.transacaoPixId());
        org.junit.jupiter.api.Assertions.assertEquals(enviada.transacaoPixId(), recebida.transacaoPixId());
        org.junit.jupiter.api.Assertions.assertNotEquals(enviada.id(), recebida.id());
        org.junit.jupiter.api.Assertions.assertEquals(enviada.valor(), recebida.valor());
        org.junit.jupiter.api.Assertions.assertEquals(enviada.dataHora(), recebida.dataHora());
    }

    @Test
    void deveListarSomenteMovimentacoesDaContaEmOrdemDecrescente() throws Exception {
        mockMvc.perform(get(ENDPOINT).param("contaId", contaA.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].contaId").value(contaA.toString()))
                .andExpect(jsonPath("$[1].contaId").value(contaA.toString()))
                .andExpect(jsonPath("$[2].contaId").value(contaA.toString()))
                .andExpect(jsonPath("$[3].contaId").value(contaA.toString()))
                .andExpect(jsonPath("$[0].descricao").value("Pix enviado A mais recente"))
                .andExpect(jsonPath("$[1].descricao").value("Pix recebido A"))
                .andExpect(jsonPath("$[2].descricao").value("Pix enviado A"))
                .andExpect(jsonPath("$[3].descricao").value("Depósito A"));
    }

    @Test
    void deveRetornarExtratoVazio() throws Exception {
        mockMvc.perform(get(ENDPOINT).param("contaId", contaC.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void deveConsultarMovimentacaoExistente() throws Exception {
        mockMvc.perform(get(ENDPOINT + "/{id}", movimentacaoId).param("contaId", contaA.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(movimentacaoId.toString()))
                .andExpect(jsonPath("$.contaId").value(contaA.toString()))
                .andExpect(jsonPath("$.tipo").value("DEPOSITO"))
                .andExpect(jsonPath("$.natureza").value("ENTRADA"))
                .andExpect(jsonPath("$.valor").value(1000.00));
    }

    @Test
    void deveRetornar404ParaMovimentacaoDeOutraConta() throws Exception {
        mockMvc.perform(get(ENDPOINT + "/{id}", movimentacaoId).param("contaId", contaB.toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Movimentação não encontrada."));
    }

    @Test
    void deveRetornar404ParaMovimentacaoInexistente() throws Exception {
        mockMvc.perform(get(ENDPOINT + "/{id}", UUID.randomUUID()).param("contaId", contaA.toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Movimentação não encontrada."));
    }

    @Test
    void deveRetornar404ParaContaInexistente() throws Exception {
        mockMvc.perform(get(ENDPOINT).param("contaId", UUID.randomUUID().toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Conta não encontrada."));
    }

    @Test
    void deveFiltrarMovimentacoesPorTipo() throws Exception {
        mockMvc.perform(get(ENDPOINT).param("contaId", contaA.toString()).param("tipo", "PIX_ENVIADO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].tipo").value("PIX_ENVIADO"))
                .andExpect(jsonPath("$[1].tipo").value("PIX_ENVIADO"))
                .andExpect(jsonPath("$[0].natureza").value("SAIDA"))
                .andExpect(jsonPath("$[1].natureza").value("SAIDA"));
    }

    @Test
    void deveFiltrarPorPeriodoComDatasInclusivas() throws Exception {
        mockMvc.perform(get(ENDPOINT).param("contaId", contaA.toString()).param("dataInicio", "2026-12-03").param("dataFim", "2026-12-05"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].descricao").value("Pix recebido A"))
                .andExpect(jsonPath("$[1].descricao").value("Pix enviado A"));
    }

    @Test
    void deveFiltrarSomentePorDataInicial() throws Exception {
        mockMvc.perform(get(ENDPOINT).param("contaId", contaA.toString()).param("dataInicio", "2026-12-05"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].descricao").value("Pix enviado A mais recente"))
                .andExpect(jsonPath("$[1].descricao").value("Pix recebido A"));
    }

    @Test
    void deveFiltrarSomentePorDataFinal() throws Exception {
        mockMvc.perform(get(ENDPOINT).param("contaId", contaA.toString()).param("dataFim", "2026-12-03"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].descricao").value("Pix enviado A"))
                .andExpect(jsonPath("$[1].descricao").value("Depósito A"));
    }

    @Test
    void deveCombinarFiltrosDeTipoEPeriodo() throws Exception {
        mockMvc.perform(get(ENDPOINT).param("contaId", contaA.toString()).param("tipo", "PIX_ENVIADO").param("dataInicio", "2026-12-03").param("dataFim", "2026-12-05"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].tipo").value("PIX_ENVIADO"))
                .andExpect(jsonPath("$[0].valor").value(150.00))
                .andExpect(jsonPath("$[0].contaId").value(contaA.toString()));
    }

    @Test
    void deveRetornar400ParaPeriodoInvertido() throws Exception {
        mockMvc.perform(get(ENDPOINT).param("contaId", contaA.toString()).param("dataInicio", "2026-12-08").param("dataFim", "2026-12-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("A data inicial não pode ser posterior à data final."));
    }

    @Test
    void deveRetornar400ParaTipoInvalido() throws Exception {
        mockMvc.perform(get(ENDPOINT).param("contaId", contaA.toString()).param("tipo", "INVALIDO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("O parâmetro 'tipo' possui um formato inválido."));
    }

    @Test
    void deveRetornar400ParaContaIdInvalido() throws Exception {
        mockMvc.perform(get(ENDPOINT).param("contaId", "id-invalido"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("O parâmetro 'contaId' possui um formato inválido."));
    }

    @Test
    void deveRetornar400ParaMovimentacaoIdInvalido() throws Exception {
        mockMvc.perform(get(ENDPOINT + "/{id}", "id-invalido").param("contaId", contaA.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("O parâmetro 'id' possui um formato inválido."));
    }

    @Test
    void deveRetornar400ParaContaIdAusente() throws Exception {
        mockMvc.perform(get(ENDPOINT))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("O parâmetro 'contaId' deve ser informado."));
    }

    @Test
    void deveRetornar400ParaDataInvalida() throws Exception {
        mockMvc.perform(get(ENDPOINT).param("contaId", contaA.toString()).param("dataInicio", "05/12/2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("O parâmetro 'dataInicio' possui um formato inválido."));
    }

    @Test
    void naoDeveCriarMovimentacoesDuranteConsultas() throws Exception {
        long quantidadeAntes = movimentacaoRepository.count();

        mockMvc.perform(get(ENDPOINT).param("contaId", contaA.toString()))
                .andExpect(status().isOk());

        mockMvc.perform(get(ENDPOINT + "/{id}", movimentacaoId).param("contaId", contaA.toString()))
                .andExpect(status().isOk());

        long quantidadeDepois = movimentacaoRepository.count();

        org.junit.jupiter.api.Assertions.assertEquals(quantidadeAntes, quantidadeDepois);
    }
}
