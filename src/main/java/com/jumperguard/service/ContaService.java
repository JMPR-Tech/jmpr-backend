package com.jumperguard.service;

import com.jumperguard.dto.ConfiguracaoSegurancaRequestDTO;
import com.jumperguard.dto.ConfiguracaoSegurancaResponseDTO;
import com.jumperguard.dto.ContaResponseDTO;
import com.jumperguard.dto.SaldoResponseDTO;
import com.jumperguard.exception.ContaInativaException;
import com.jumperguard.exception.ContaJaExistenteException;
import com.jumperguard.exception.ContaNaoEncontradaException;
import com.jumperguard.exception.SaldoInsuficienteException;
import com.jumperguard.exception.ValorMovimentacaoInvalidoException;
import com.jumperguard.generator.NumeroContaGenerator;
import com.jumperguard.mapper.ContaMapper;
import com.jumperguard.model.Cliente;
import com.jumperguard.model.Conta;
import com.jumperguard.model.StatusConta;
import com.jumperguard.model.TipoConta;
import com.jumperguard.repository.ContaRepository;

import jakarta.persistence.EntityManager;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class ContaService {
    private static final int MAX_TENTATIVAS = 10;
    private static final BigDecimal SALDO_MAXIMO = new BigDecimal("99999999999999999.99");

    private final ContaRepository contaRepository;
    private final ContaMapper contaMapper;
    private final NumeroContaGenerator numeroContaGenerator;
    private final EntityManager entityManager;

    public ContaService(
            ContaRepository contaRepository,
            ContaMapper contaMapper,
            NumeroContaGenerator numeroContaGenerator,
            EntityManager entityManager
    ) {
        this.contaRepository = contaRepository;
        this.contaMapper = contaMapper;
        this.numeroContaGenerator = numeroContaGenerator;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public ContaResponseDTO buscar(UUID id) {
        Conta conta = buscarContaPorId(id);

        return contaMapper.toResponseDTO(conta);
    }

    @Transactional(readOnly = true)
    public SaldoResponseDTO buscarSaldo(UUID id) {
        Conta conta = buscarContaPorId(id);

        return contaMapper.toSaldoResponseDTO(conta);
    }

    @Transactional
    public Conta criarConta(Cliente cliente) {
        if (cliente == null || cliente.getId() == null) {
            throw new IllegalArgumentException("É necessário um cliente cadastrado para criar uma conta.");
        }

        if (contaRepository.existsByClienteId(cliente.getId())) {
            throw new ContaJaExistenteException("O cliente já possui uma conta digital.");
        }

        UUID contaId = UUID.randomUUID();
        LocalDateTime dataCriacao = LocalDateTime.now();
        BigDecimal saldoInicial = BigDecimal.ZERO.setScale(2);

        for (int tentativa = 0; tentativa < MAX_TENTATIVAS; tentativa++) {
            String numeroConta = numeroContaGenerator.gerar();

            int registrosInseridos =
                    contaRepository.inserirContaSeNumeroDisponivel(
                            contaId,
                            numeroConta,
                            TipoConta.CONTA_DIGITAL.name(),
                            StatusConta.ATIVA.name(),
                            saldoInicial,
                            cliente.getId(),
                            dataCriacao
                    );

            if (registrosInseridos == 1) {
                return contaRepository.findById(contaId)
                        .orElseThrow(() -> new IllegalStateException("Não foi possível recuperar a conta digital criada."));
            }
        }

        throw new IllegalStateException("Não foi possível gerar um número de conta disponível.");
    }

    @Transactional
    public void creditar(UUID contaId, BigDecimal valor) {
        BigDecimal valorValidado = validarValorMovimentacao(valor);
        Conta conta = buscarContaParaMovimentacao(contaId);

        validarContaAtiva(conta);

        BigDecimal novoSaldo = conta.getSaldo().add(valorValidado);

        if (novoSaldo.compareTo(SALDO_MAXIMO) > 0) {
            throw new ValorMovimentacaoInvalidoException("A operação ultrapassa o limite de saldo suportado.");
        }

        conta.setSaldo(novoSaldo);
        contaRepository.save(conta);
    }

    @Transactional
    public void debitar(UUID contaId, BigDecimal valor) {
        BigDecimal valorValidado = validarValorMovimentacao(valor);
        Conta conta = buscarContaParaMovimentacao(contaId);

        validarContaAtiva(conta);

        if (conta.getSaldo().compareTo(valorValidado) < 0) {
            throw new SaldoInsuficienteException("Saldo insuficiente para realizar a operação.");
        }

        BigDecimal novoSaldo = conta.getSaldo().subtract(valorValidado);

        conta.setSaldo(novoSaldo);
        contaRepository.save(conta);
    }

    private Conta buscarContaPorId(UUID id) {
        return contaRepository.findById(id)
                .orElseThrow(() -> new ContaNaoEncontradaException("Conta não encontrada."));
    }

    private Conta buscarContaParaMovimentacao(UUID contaId) {
        if (contaId == null) {
            throw new ValorMovimentacaoInvalidoException("O identificador da conta deve ser informado.");
        }

        Conta conta = contaRepository.findByIdForUpdate(contaId)
                .orElseThrow(() -> new ContaNaoEncontradaException("Conta não encontrada."));

        entityManager.flush();
        entityManager.refresh(conta);

        return conta;
    }

    private void validarContaAtiva(Conta conta) {
        if (conta.getStatus() != StatusConta.ATIVA) {
            throw new ContaInativaException("A conta precisa estar ativa para realizar movimentações financeiras.");
        }
    }

    private BigDecimal validarValorMovimentacao(BigDecimal valor) {
        if (valor == null) {
            throw new ValorMovimentacaoInvalidoException("O valor da movimentação deve ser informado.");
        }

        if (valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValorMovimentacaoInvalidoException("O valor da movimentação deve ser maior que zero.");
        }

        if (valor.compareTo(SALDO_MAXIMO) > 0) {
            throw new ValorMovimentacaoInvalidoException("O valor da movimentação ultrapassa o limite suportado.");
        }

        try {
            return valor.setScale(2, RoundingMode.UNNECESSARY);

        } catch (ArithmeticException ex) {
            throw new ValorMovimentacaoInvalidoException("O valor da movimentação deve possuir no máximo duas casas decimais significativas.");
        }
    }

    @Transactional(readOnly = true)
    public ContaResponseDTO buscarPorClienteId(UUID clienteId) {

        Conta conta = contaRepository.findByClienteId(clienteId)
                .orElseThrow(() -> new ContaNaoEncontradaException(
                        "Conta não encontrada para o cliente informado."
                ));

        return contaMapper.toResponseDTO(conta);
    }

    @Transactional(readOnly = true)
    public ConfiguracaoSegurancaResponseDTO buscarConfiguracaoSeguranca(UUID contaId) {

        Conta conta = contaRepository.findById(contaId)
                .orElseThrow(() ->
                        new ContaNaoEncontradaException("Conta não encontrada.")
                );

        return new ConfiguracaoSegurancaResponseDTO(
                conta.getId(),
                conta.isModoProtecaoAtivo(),
                conta.getHorarioProtecaoInicio(),
                conta.getHorarioProtecaoFim()
        );
    }

    @Transactional
    public ConfiguracaoSegurancaResponseDTO atualizarConfiguracaoSeguranca(
            UUID contaId,
            ConfiguracaoSegurancaRequestDTO request
    ) {

        Conta conta = contaRepository.findById(contaId)
                .orElseThrow(() ->
                        new ContaNaoEncontradaException("Conta não encontrada.")
                );

        conta.setModoProtecaoAtivo(request.getModoProtecaoAtivo());
        conta.setHorarioProtecaoInicio(request.getHorarioProtecaoInicio());
        conta.setHorarioProtecaoFim(request.getHorarioProtecaoFim());

        Conta contaAtualizada = contaRepository.save(conta);

        return new ConfiguracaoSegurancaResponseDTO(
                contaAtualizada.getId(),
                contaAtualizada.isModoProtecaoAtivo(),
                contaAtualizada.getHorarioProtecaoInicio(),
                contaAtualizada.getHorarioProtecaoFim()
        );
    }


}
