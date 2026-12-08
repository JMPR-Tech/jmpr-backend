package com.jumperguard.mapper;

import com.jumperguard.dto.ContaResponseDTO;
import com.jumperguard.dto.SaldoResponseDTO;
import com.jumperguard.model.Conta;
import org.springframework.stereotype.Component;

@Component
public class ContaMapper {
    public ContaResponseDTO toResponseDTO(Conta conta) {
        return new ContaResponseDTO(
                conta.getId(),
                conta.getNumeroConta(),
                conta.getTipo(),
                conta.getStatus(),
                conta.getCliente().getId(),
                conta.getCliente().getNomeCompleto(),
                conta.getDataCriacao()
        );
    }

    public SaldoResponseDTO toSaldoResponseDTO(Conta conta) {
        return new SaldoResponseDTO(conta.getId(), conta.getSaldo());
    }
}
