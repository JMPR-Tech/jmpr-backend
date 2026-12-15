
package com.jumperguard.mapper;

import com.jumperguard.dto.LoginResponseDTO;
import com.jumperguard.model.Cliente;
import org.springframework.stereotype.Component;

@Component
public class LoginMapper {

    public LoginResponseDTO toResponseDTO(Cliente cliente) {

        return new LoginResponseDTO(
                cliente.getId(),
                cliente.getNomeCompleto(),
                cliente.getCpf(),
                cliente.getEmail(),
                cliente.getTelefone(),
                cliente.getDataNascimento(),
                cliente.getEndereco(),
                cliente.getDataCriacao()
        );
    }
}
