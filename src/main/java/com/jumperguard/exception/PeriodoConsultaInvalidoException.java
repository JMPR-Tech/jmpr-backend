package com.jumperguard.exception;

public class PeriodoConsultaInvalidoException extends RuntimeException {
    public PeriodoConsultaInvalidoException(String mensagem) {
        super(mensagem);
    }
}