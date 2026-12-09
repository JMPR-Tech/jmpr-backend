package com.jumperguard.controller;

import com.jumperguard.dto.ConfiguracaoSegurancaRequestDTO;
import com.jumperguard.dto.ConfiguracaoSegurancaResponseDTO;
import com.jumperguard.dto.ContaResponseDTO;
import com.jumperguard.dto.SaldoResponseDTO;
import com.jumperguard.service.ContaService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/contas")
public class ContaController {
    private final ContaService contaService;

    public ContaController(ContaService contaService) {
        this.contaService = contaService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<ContaResponseDTO> buscarConta(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(contaService.buscar(id));
    }

    @GetMapping("/{id}/saldo")
    public ResponseEntity<SaldoResponseDTO> buscarSaldo(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(contaService.buscarSaldo(id));
    }

    @GetMapping("/cliente/{clienteId}")
    public ResponseEntity<ContaResponseDTO> buscarContaPorCliente(
            @PathVariable("clienteId") UUID clienteId
    ) {
        return ResponseEntity.ok(
                contaService.buscarPorClienteId(clienteId)
        );
    }

    @GetMapping("/{id}/seguranca")
    public ResponseEntity<ConfiguracaoSegurancaResponseDTO> buscarConfiguracaoSeguranca(
            @PathVariable UUID id
    ) {
        ConfiguracaoSegurancaResponseDTO resposta =
                contaService.buscarConfiguracaoSeguranca(id);

        return ResponseEntity.ok(resposta);
    }

    @PutMapping("/{id}/seguranca")
    public ResponseEntity<ConfiguracaoSegurancaResponseDTO> atualizarConfiguracaoSeguranca(
            @PathVariable UUID id,
            @Valid @RequestBody ConfiguracaoSegurancaRequestDTO request
    ) {
        ConfiguracaoSegurancaResponseDTO resposta =
                contaService.atualizarConfiguracaoSeguranca(id, request);

        return ResponseEntity.ok(resposta);
    }

}
