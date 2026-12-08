package com.jumperguard.exception;

import java.util.UUID;

public class DepositoNaoEncontradoException extends RuntimeException {
    public DepositoNaoEncontradoException(UUID id) {
        super("Depósito não encontrado: " + id);
    }
}
