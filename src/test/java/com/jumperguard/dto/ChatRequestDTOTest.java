package com.jumperguard.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ChatRequestDTOTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    @DisplayName("Mensagem válida, sem conversaId (nova conversa), não tem erros")
    void deveAceitarMensagemValidaSemConversa() {
        assertTrue(validator.validate(new ChatRequestDTO(UUID.randomUUID(), null, "Como faço um Pix?")).isEmpty());
    }

    @Test
    @DisplayName("Sem clienteId: erro de validação no clienteId")
    void deveRejeitarSemClienteId() {
        Set<ConstraintViolation<ChatRequestDTO>> erros = validator.validate(new ChatRequestDTO(null, null, "Oi"));

        assertEquals(1, erros.size());
        assertEquals("clienteId", erros.iterator().next().getPropertyPath().toString());
    }

    @Test
    @DisplayName("Mensagem válida com conversaId não tem erros")
    void deveAceitarMensagemValidaComConversa() {
        assertTrue(validator.validate(new ChatRequestDTO(UUID.randomUUID(), UUID.randomUUID(), "Oi")).isEmpty());
    }

    @ParameterizedTest(name = "mensagem = \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t", "\n"})
    @DisplayName("Rejeita mensagem nula, vazia ou só com espaços")
    void deveRejeitarMensagemVazia(String mensagem) {
        Set<ConstraintViolation<ChatRequestDTO>> erros = validator.validate(new ChatRequestDTO(UUID.randomUUID(), null, mensagem));

        assertEquals(1, erros.size());
        ConstraintViolation<ChatRequestDTO> erro = erros.iterator().next();
        assertEquals("mensagem", erro.getPropertyPath().toString());
        assertEquals("A mensagem é obrigatória", erro.getMessage());
    }

    @Test
    @DisplayName("Aceita mensagem com exatamente 1000 caracteres")
    void deveAceitarMensagemNoLimite() {
        assertTrue(validator.validate(new ChatRequestDTO(UUID.randomUUID(), null, "a".repeat(1000))).isEmpty());
    }

    @Test
    @DisplayName("Rejeita mensagem com mais de 1000 caracteres")
    void deveRejeitarMensagemAcimaDoLimite() {
        Set<ConstraintViolation<ChatRequestDTO>> erros = validator.validate(new ChatRequestDTO(UUID.randomUUID(), null, "a".repeat(1001)));

        assertEquals(1, erros.size());
        assertEquals("A mensagem deve ter no máximo 1000 caracteres", erros.iterator().next().getMessage());
    }
}
