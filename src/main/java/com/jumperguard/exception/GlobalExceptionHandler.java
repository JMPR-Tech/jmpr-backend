package com.jumperguard.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ClienteNaoEncontradoException.class)
    public ResponseEntity<com.jumperguard.exception.ErrorResponse> handleClienteNaoEncontrado(ClienteNaoEncontradoException ex) {
        com.jumperguard.exception.ErrorResponse corpo =
                new com.jumperguard.exception.ErrorResponse(
                        ex.getMessage(),
                        LocalDateTime.now()
                );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(corpo);
    }

    @ExceptionHandler(CpfJaCadastradoException.class)
    public ResponseEntity<com.jumperguard.exception.ErrorResponse> handleCpfJaCadastrado(CpfJaCadastradoException ex) {
        com.jumperguard.exception.ErrorResponse corpo =
                new com.jumperguard.exception.ErrorResponse(
                        ex.getMessage(),
                        LocalDateTime.now()
                );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(corpo);
    }

    @ExceptionHandler(EmailJaCadastradoException.class)
    public ResponseEntity<com.jumperguard.exception.ErrorResponse> handleEmailJaCadastrado(EmailJaCadastradoException ex) {
        com.jumperguard.exception.ErrorResponse corpo =
                new com.jumperguard.exception.ErrorResponse(
                        ex.getMessage(),
                        LocalDateTime.now()
                );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(corpo);
    }

    @ExceptionHandler(ContaNaoEncontradaException.class)
    public ResponseEntity<ErrorResponse> handleContaNaoEncontrada(ContaNaoEncontradaException ex) {
        ErrorResponse corpo = new ErrorResponse(
                ex.getMessage(),
                LocalDateTime.now()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(corpo);
    }

    @ExceptionHandler(DepositoNaoEncontradoException.class)
    public ResponseEntity<ErrorResponse> handleDepositoNaoEncontrado(DepositoNaoEncontradoException ex) {
        ErrorResponse corpo = new ErrorResponse(
                ex.getMessage(),
                LocalDateTime.now()
        );

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(corpo);
    }


    @ExceptionHandler(ContaJaExistenteException.class)
    public ResponseEntity<ErrorResponse> handleContaJaExistente(ContaJaExistenteException ex) {
        ErrorResponse corpo = new ErrorResponse(
                ex.getMessage(),
                LocalDateTime.now()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(corpo);
    }

    @ExceptionHandler(SaldoInsuficienteException.class)
    public ResponseEntity<ErrorResponse> handleSaldoInsuficiente(SaldoInsuficienteException ex) {
        ErrorResponse corpo = new ErrorResponse(
                ex.getMessage(),
                LocalDateTime.now()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(corpo);
    }

    @ExceptionHandler(ContaInativaException.class)
    public ResponseEntity<ErrorResponse> handleContaInativa(ContaInativaException ex) {
        ErrorResponse corpo = new ErrorResponse(
                ex.getMessage(),
                LocalDateTime.now()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(corpo);
    }

    @ExceptionHandler(ValorMovimentacaoInvalidoException.class)
    public ResponseEntity<ErrorResponse> handleValorMovimentacaoInvalido(ValorMovimentacaoInvalidoException ex) {
        ErrorResponse corpo = new ErrorResponse(
                ex.getMessage(),
                LocalDateTime.now()
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(corpo);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<com.jumperguard.exception.ErrorResponse> handleValidacao(MethodArgumentNotValidException ex) {
        String mensagem = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(erro -> erro.getField() + ": " + erro.getDefaultMessage())
                .findFirst()
                .orElse("Dados inválidos.");

        com.jumperguard.exception.ErrorResponse corpo =
                new com.jumperguard.exception.ErrorResponse(
                        mensagem,
                        LocalDateTime.now()
                );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(corpo);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<com.jumperguard.exception.ErrorResponse> handleTipoInvalido(MethodArgumentTypeMismatchException ex) {
        String mensagem = "O parâmetro '" + ex.getName()
                + "' possui um formato inválido.";

        com.jumperguard.exception.ErrorResponse corpo =
                new com.jumperguard.exception.ErrorResponse(
                        mensagem,
                        LocalDateTime.now()
                );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(corpo);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<com.jumperguard.exception.ErrorResponse> handleErroInterno(Exception ex) {
        logger.error("Erro interno inesperado na aplicação.", ex);

        com.jumperguard.exception.ErrorResponse corpo =
                new com.jumperguard.exception.ErrorResponse(
                        "Ocorreu um erro interno no servidor. Tente novamente mais tarde.",
                        LocalDateTime.now()
                );

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(corpo);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleJsonInvalido(HttpMessageNotReadableException ex) {
        return ResponseEntity.badRequest()
                .body(new ErrorResponse(
                        "Corpo da requisição inválido ou mal formatado.",
                        LocalDateTime.now()
                ));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleRotaInexistente(NoResourceFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse(
                        "Rota não encontrada.",
                        LocalDateTime.now()
                ));
    }

    // == Assistente de IA ==

    @ExceptionHandler(ConversaNaoEncontradaException.class)
    public ResponseEntity<ErrorResponse> handleConversaNaoEncontrada(ConversaNaoEncontradaException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ErrorResponse(ex.getMessage(), LocalDateTime.now()));
    }

    // 502: o Groq respondeu com erro ou a chave não está configurada
    // 504: o Groq demorou demais para responder
    @ExceptionHandler(AssistenteIndisponivelException.class)
    public ResponseEntity<ErrorResponse> handleAssistenteIndisponivel(AssistenteIndisponivelException ex) {
        HttpStatus status = ex.isTempoEsgotado() ? HttpStatus.GATEWAY_TIMEOUT : HttpStatus.BAD_GATEWAY;
        return ResponseEntity.status(status)
                .body(new ErrorResponse(ex.getMessage(), LocalDateTime.now()));
    }

    // == Pix ==

    @ExceptionHandler(PixEstadoInvalidoException.class)
    public ResponseEntity<ErrorResponse> handlePixEstadoInvalido(
            PixEstadoInvalidoException ex
    ) {
        ErrorResponse corpo = new ErrorResponse(
                ex.getMessage(),
                LocalDateTime.now()
        );

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(corpo);
    }

    @ExceptionHandler(PixNaoEncontradoException.class)
    public ResponseEntity<ErrorResponse> handlePixNaoEncontrado(
            PixNaoEncontradoException ex) {

        ErrorResponse corpo = new ErrorResponse(
                ex.getMessage(),
                LocalDateTime.now()
        );

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(corpo);
    }

    @ExceptionHandler(MlIntegracaoException.class)
    public ResponseEntity<ErrorResponse> handleMlIntegracao(
            MlIntegracaoException ex
    ) {
        logger.error("Falha na integração com a API de Machine Learning.", ex);

        ErrorResponse corpo = new ErrorResponse(
                "Não foi possível realizar a análise de risco. Tente novamente mais tarde.",
                LocalDateTime.now()
        );

        return ResponseEntity
                .status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(corpo);
    }

    @ExceptionHandler(PixParaPropriaContaException.class)
    public ResponseEntity<ErrorResponse> handlePixParaPropriaConta(
            PixParaPropriaContaException ex
    ) {
        ErrorResponse corpo = new ErrorResponse(
                ex.getMessage(),
                LocalDateTime.now()
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(corpo);
    }

    @ExceptionHandler(PixRequisicaoInvalidaException.class)
    public ResponseEntity<ErrorResponse> handlePixRequisicaoInvalida(
            PixRequisicaoInvalidaException ex
    ) {
        ErrorResponse corpo = new ErrorResponse(
                ex.getMessage(),
                LocalDateTime.now()
        );

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(corpo);
    }

}
