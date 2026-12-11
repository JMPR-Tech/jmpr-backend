package com.jumperguard.service;

import com.jumperguard.dto.DepositoRequestDTO;
import com.jumperguard.dto.DepositoResponseDTO;
import com.jumperguard.exception.ContaNaoEncontradaException;
import com.jumperguard.exception.DepositoNaoEncontradoException;
import com.jumperguard.mapper.DepositoMapper;
import com.jumperguard.model.Conta;
import com.jumperguard.model.Deposito;
import com.jumperguard.model.TipoMovimentacao;
import com.jumperguard.repository.ContaRepository;
import com.jumperguard.repository.DepositoRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class DepositoService {

    private final DepositoRepository depositoRepository;
    private final ContaRepository contaRepository;
    private final ContaService contaService;
    private final DepositoMapper mapper;
    private final MovimentacaoService movimentacaoService;

    public DepositoService(
            DepositoRepository depositoRepository,
            ContaRepository contaRepository,
            ContaService contaService,
            DepositoMapper mapper,
            MovimentacaoService movimentacaoService
    ) {
        this.depositoRepository = depositoRepository;
        this.contaRepository = contaRepository;
        this.contaService = contaService;
        this.mapper = mapper;
        this.movimentacaoService = movimentacaoService;
    }

    @Transactional
    public DepositoResponseDTO depositar(DepositoRequestDTO request) {
        contaService.creditar(request.contaId(), request.valor());

        Conta conta = contaRepository.findById(request.contaId())
                .orElseThrow(() -> new ContaNaoEncontradaException("Conta não encontrada."));

        Deposito deposito = depositoRepository.save(
                new Deposito(conta, request.valor())
        );

        movimentacaoService.registrar(
                request.contaId(),
                TipoMovimentacao.DEPOSITO,
                "Depósito realizado",
                deposito.getValor(),
                deposito.getDataHora()
        );

        return mapper.toResponse(deposito);
    }

    @Transactional(readOnly = true)
    public List<DepositoResponseDTO> listar() {
        return depositoRepository.findAll().stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DepositoResponseDTO> listarPorConta(UUID contaId) {
        if (!contaRepository.existsById(contaId)) {
            throw new ContaNaoEncontradaException("Conta não encontrada.");
        }

        return depositoRepository.findByContaId(contaId).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public DepositoResponseDTO buscarPorId(UUID id) {
        return depositoRepository.findById(id)
                .map(mapper::toResponse)
                .orElseThrow(() -> new DepositoNaoEncontradoException(id));
    }
}