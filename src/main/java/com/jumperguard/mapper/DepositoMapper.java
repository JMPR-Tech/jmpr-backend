package com.jumperguard.mapper;

import com.jumperguard.dto.DepositoResponseDTO;
import com.jumperguard.model.Deposito;
import org.springframework.stereotype.Component;

@Component
public class DepositoMapper {

    public DepositoResponseDTO toResponse(Deposito deposito) {
        return new DepositoResponseDTO(
                deposito.getId(),
                deposito.getConta().getId() ,
                deposito.getValor(),
                deposito.getStatus(),
                deposito.getDataHora()
        );
    }
}