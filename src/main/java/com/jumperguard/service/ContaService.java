package com.jumperguard.service;

import com.jumperguard.dto.ContaResponseDTO;
import com.jumperguard.dto.SaldoResponseDTO;
import com.jumperguard.exception.ContaJaExistenteException;
import com.jumperguard.exception.ContaNaoEncontradaException;
import com.jumperguard.generator.NumeroContaGenerator;
import com.jumperguard.mapper.ContaMapper;
import com.jumperguard.model.Cliente;
import com.jumperguard.model.Conta;
import com.jumperguard.model.StatusConta;
import com.jumperguard.model.TipoConta;
import com.jumperguard.repository.ContaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class ContaService {
    private static final int MAX_TENTATIVAS = 10;
    private final ContaRepository contaRepository;
    private final ContaMapper contaMapper;
    private final NumeroContaGenerator numeroContaGenerator;

    public ContaService(ContaRepository contaRepository, ContaMapper contaMapper, NumeroContaGenerator numeroContaGenerator) {
        this.contaRepository = contaRepository;
        this.contaMapper = contaMapper;
        this.numeroContaGenerator = numeroContaGenerator;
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

    private Conta buscarContaPorId(UUID id) {
        return contaRepository.findById(id)
                .orElseThrow(() -> new ContaNaoEncontradaException("Conta não encontrada."));
    }
}
