package com.jumperguard.exception;

public class MovimentacaoNaoEncontradaException extends RuntimeException {
    public MovimentacaoNaoEncontradaException(String mensagem) {
        super(mensagem);
    }
}