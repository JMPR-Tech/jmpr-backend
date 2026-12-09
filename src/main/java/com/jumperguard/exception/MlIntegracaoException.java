
package com.jumperguard.exception;

public class MlIntegracaoException extends RuntimeException {

    public MlIntegracaoException(String message) {
        super(message);
    }

    public MlIntegracaoException(String message, Throwable cause) {
        super(message, cause);
    }
}
