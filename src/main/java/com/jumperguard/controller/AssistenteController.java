package com.jumperguard.controller;

import com.jumperguard.dto.ChatRequestDTO;
import com.jumperguard.dto.ChatResponseDTO;
import com.jumperguard.dto.ConversaDetalheResponseDTO;
import com.jumperguard.dto.ConversaResponseDTO;
import com.jumperguard.service.AssistenteService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/assistente")
public class AssistenteController {

    private final AssistenteService assistenteService;

    public AssistenteController(AssistenteService assistenteService) {
        this.assistenteService = assistenteService;
    }

    @PostMapping("/chat")
    public ChatResponseDTO enviarMensagem(@Valid @RequestBody ChatRequestDTO dto) {
        return assistenteService.enviarMensagem(dto);
    }

    @GetMapping("/conversas")
    public List<ConversaResponseDTO> listarConversas(@RequestParam UUID clienteId) {
        return assistenteService.listarConversas(clienteId);
    }

    @GetMapping("/conversas/{id}")
    public ConversaDetalheResponseDTO buscarConversa(@PathVariable UUID id, @RequestParam UUID clienteId) {
        return assistenteService.buscarConversa(id, clienteId);
    }
}
