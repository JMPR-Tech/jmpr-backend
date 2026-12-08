package com.jumperguard.controller;

import com.jumperguard.dto.ContaResponseDTO;
import com.jumperguard.dto.SaldoResponseDTO;
import com.jumperguard.service.ContaService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
