package com.jumperguard.service;

import com.jumperguard.dto.ContaResponseDTO;
import com.jumperguard.dto.SaldoResponseDTO;
import com.jumperguard.exception.ContaJaExistenteException;
import com.jumperguard.exception.ContaNaoEncontradaException;
import com.jumperguard.mapper.ContaMapper;
import com.jumperguard.model.Cliente;
import com.jumperguard.model.Conta;
import com.jumperguard.model.StatusConta;
import com.jumperguard.model.TipoConta;
import com.jumperguard.repository.ContaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

@Service
public class ContaService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_TENTATIVAS = 10;

    private final ContaRepository contaRepository;
    private final ContaMapper contaMapper;

    public ContaService(ContaRepository contaRepository, ContaMapper contaMapper) {
        this.contaRepository = contaRepository;
        this.contaMapper = contaMapper;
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

        Conta conta = new Conta();

        conta.setNumeroConta(gerarNumeroConta());
        conta.setTipo(TipoConta.CONTA_DIGITAL);
        conta.setStatus(StatusConta.ATIVA);
        conta.setSaldo(BigDecimal.ZERO.setScale(2));
        conta.setCliente(cliente);
        conta.setDataCriacao(LocalDateTime.now());

        return contaRepository.save(conta);
    }

    private Conta buscarContaPorId(UUID id) {
        return contaRepository.findById(id)
                .orElseThrow(() -> new ContaNaoEncontradaException("Conta não encontrada."));
    }

    private String gerarNumeroConta() {
        for (int tentativa = 0; tentativa < MAX_TENTATIVAS; tentativa++) {
            String numeroConta = String.format(
                    Locale.ROOT,
                    "%08d",
                    RANDOM.nextInt(100_000_000)
            );

            if (!contaRepository.existsByNumeroConta(numeroConta)) {
                return numeroConta;
            }
        }

        throw new IllegalStateException("Não foi possível gerar um número de conta disponível.");
    }
}
