
package com.jumperguard.controller;

import com.jumperguard.dto.PixRequestDTO;
import com.jumperguard.dto.PixResponseDTO;
import com.jumperguard.dto.PixVerificacaoRequestDTO;
import com.jumperguard.service.PixService;

import jakarta.validation.Valid;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/pix")
public class PixController {

    private final PixService pixService;

    public PixController(PixService pixService) {
        this.pixService = pixService;
    }

    @PostMapping
    public ResponseEntity<PixResponseDTO> solicitarPix(
            @Valid @RequestBody PixRequestDTO dto
    ) {
        PixResponseDTO resposta = pixService.solicitarPix(dto);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(resposta);
    }

    @PutMapping("/{id}/confirmar")
    public ResponseEntity<PixResponseDTO> confirmarPix(
            @PathVariable UUID id
    ) {
        PixResponseDTO resposta = pixService.confirmarPix(id);

        return ResponseEntity.ok(resposta);
    }

    @PutMapping("/{id}/verificar")
    public ResponseEntity<PixResponseDTO> verificarPix(
            @PathVariable UUID id,
            @Valid @RequestBody PixVerificacaoRequestDTO request
    ) {
        PixResponseDTO resposta = pixService.verificarPix(id, request);
        return ResponseEntity.ok(resposta);
    }

    @GetMapping("/conta/{contaId}/avisos-horario")
    public ResponseEntity<List<PixResponseDTO>> buscarAvisosHorarioProtecao(
            @PathVariable UUID contaId
    ) {
        List<PixResponseDTO> avisos =
                pixService.buscarAvisosHorarioProtecao(contaId);

        return ResponseEntity.ok(avisos);
    }

    @PutMapping("/{id}/cancelar")
    public ResponseEntity<PixResponseDTO> cancelarPix(
            @PathVariable UUID id
    ) {
        PixResponseDTO resposta = pixService.cancelarPix(id);

        return ResponseEntity.ok(resposta);
    }
}
