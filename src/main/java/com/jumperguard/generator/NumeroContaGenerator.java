package com.jumperguard.generator;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Locale;

@Component
public class NumeroContaGenerator {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int LIMITE_NUMERICO = 100_000_000;
    public String gerar() {
        return String.format(
                Locale.ROOT,
                "%08d",
                RANDOM.nextInt(LIMITE_NUMERICO)
        );
    }
}
