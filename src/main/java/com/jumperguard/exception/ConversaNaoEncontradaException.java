package com.jumperguard.exception;

import java.util.UUID;

public class ConversaNaoEncontradaException extends RuntimeException {

    public ConversaNaoEncontradaException(UUID id) {
        super("Conversa não encontrada: " + id);
    }
}