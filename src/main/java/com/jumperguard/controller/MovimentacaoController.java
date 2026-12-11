package com.jumperguard.controller;

import com.jumperguard.dto.MovimentacaoResponseDTO;
import com.jumperguard.model.TipoMovimentacao;
import com.jumperguard.service.MovimentacaoService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/movimentacoes")
public class MovimentacaoController {
    private final MovimentacaoService movimentacaoService;

    public MovimentacaoController(MovimentacaoService movimentacaoService) {
        this.movimentacaoService = movimentacaoService;
    }

    @GetMapping
    public ResponseEntity<List<MovimentacaoResponseDTO>> listar(
            @RequestParam("contaId") UUID contaId,

            @RequestParam(value = "tipo", required = false)
            TipoMovimentacao tipo,

            @RequestParam(value = "dataInicio", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate dataInicio,

            @RequestParam(value = "dataFim", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate dataFim
    ) {
        List<MovimentacaoResponseDTO> movimentacoes = movimentacaoService.listar(contaId, tipo, dataInicio, dataFim);

        return ResponseEntity.ok(movimentacoes);
    }

    @GetMapping("/{id}")
    public ResponseEntity<MovimentacaoResponseDTO> buscarPorId(
            @PathVariable("id") UUID id,
            @RequestParam("contaId") UUID contaId
    ) {
        MovimentacaoResponseDTO movimentacao = movimentacaoService.buscarPorId(id, contaId);

        return ResponseEntity.ok(movimentacao);
    }
}