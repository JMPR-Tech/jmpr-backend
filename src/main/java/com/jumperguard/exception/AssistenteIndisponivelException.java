package com.jumperguard.exception;

public class AssistenteIndisponivelException extends RuntimeException {

    private final boolean tempoEsgotado;

    public AssistenteIndisponivelException(String mensagem, boolean tempoEsgotado, Throwable causa) {
        super(mensagem, causa);
        this.tempoEsgotado = tempoEsgotado;
    }

    public boolean isTempoEsgotado() {
        return tempoEsgotado;
    }
}