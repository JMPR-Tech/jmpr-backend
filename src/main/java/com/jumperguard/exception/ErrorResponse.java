package com.jumperguard.exception;

import java.time.LocalDateTime;

public record ErrorResponse(
        String mensagem,
        LocalDateTime timestamp
) {}