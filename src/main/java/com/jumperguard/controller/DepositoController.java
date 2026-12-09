package com.jumperguard.controller;

import com.jumperguard.dto.DepositoRequestDTO;
import com.jumperguard.dto.DepositoResponseDTO;
import com.jumperguard.service.DepositoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/depositos")
public class DepositoController {

    private final DepositoService service;

    public DepositoController(DepositoService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<DepositoResponseDTO> realizar(@Valid @RequestBody DepositoRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.depositar(request));
    }

    @GetMapping
    public ResponseEntity<List<DepositoResponseDTO>> listar() {
        return ResponseEntity.ok(service.listar());
    }

    @GetMapping("/{id}")
    public ResponseEntity<DepositoResponseDTO> buscarPorId(@PathVariable UUID id) {
        return ResponseEntity.ok(service.buscarPorId(id));
    }

    @GetMapping("/conta/{contaId}")
    public ResponseEntity<List<DepositoResponseDTO>> listarPorConta(@PathVariable UUID contaId) {
        return ResponseEntity.ok(service.listarPorConta(contaId));
    }
}