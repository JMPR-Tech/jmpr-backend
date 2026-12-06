package com.jumperguard.controller;

import com.jumperguard.dto.ClienteRequestDTO;
import com.jumperguard.dto.ClienteResponseDTO;
import com.jumperguard.service.ClienteService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/cliente")
public class ClienteController {

    private final ClienteService clienteService;

    public ClienteController(ClienteService clienteService) {
        this.clienteService = clienteService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClienteResponseDTO cadastrarCliente(
            @Valid @RequestBody ClienteRequestDTO dto
    ) {
        return clienteService.cadastrar(dto);
    }

    @GetMapping
    public List<ClienteResponseDTO> listarClientes() {
        return clienteService.listar();
    }

    @GetMapping("/{id}")
    public ClienteResponseDTO buscarClientePorId(
            @PathVariable UUID id
    ) {
        return clienteService.buscar(id);
    }


    @PutMapping("/{id}")
    public ClienteResponseDTO atualizarCliente(
            @PathVariable UUID id,
            @Valid @RequestBody ClienteRequestDTO dto
    ) {
        return clienteService.atualizar(id, dto);
    }


}
