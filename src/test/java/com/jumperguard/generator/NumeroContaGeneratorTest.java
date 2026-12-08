package com.jumperguard.generator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NumeroContaGeneratorTest {
    private NumeroContaGenerator numeroContaGenerator;

    @BeforeEach
    void setUp() {
        numeroContaGenerator = new NumeroContaGenerator();
    }

    @Test
    void deveGerarNumeroContaComOitoDigitos() {
        String numeroConta = numeroContaGenerator.gerar();

        assertThat(numeroConta)
                .isNotNull()
                .hasSize(8)
                .matches("[0-9]{8}");
    }

    @Test
    void deveManterFormatoEmMultiplasGeracoes() {
        for (int i = 0; i < 1000; i++) {
            String numeroConta = numeroContaGenerator.gerar();

            assertThat(numeroConta)
                    .isNotNull()
                    .hasSize(8)
                    .matches("[0-9]{8}");
        }
    }
}
