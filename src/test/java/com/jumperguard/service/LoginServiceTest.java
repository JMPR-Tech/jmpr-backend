
package com.jumperguard.service;

import com.jumperguard.dto.LoginRequestDTO;
import com.jumperguard.dto.LoginResponseDTO;
import com.jumperguard.mapper.LoginMapper;
import com.jumperguard.model.Cliente;
import com.jumperguard.repository.ClienteRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LoginServiceTest {

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private LoginMapper loginMapper;

    @Mock
    private HttpServletRequest httpRequest;

    @Mock
    private HttpSession session;

    @InjectMocks
    private LoginService loginService;

    private Cliente cliente;
    private LoginRequestDTO loginRequest;
    private LoginResponseDTO loginResponse;

    private final UUID clienteId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        cliente = mock(Cliente.class);

        loginRequest = new LoginRequestDTO(
                "felipe@gmail.com",
                "teste123"
        );

        loginResponse = new LoginResponseDTO(
                clienteId,
                "Felipe Dilon",
                "42954661070",
                "felipe@gmail.com",
                "11999999999",
                LocalDate.of(1991, 12, 11),
                "Rua das Flores",
                LocalDateTime.now()
        );

        when(cliente.getId()).thenReturn(clienteId);
        when(cliente.getSenha()).thenReturn("senha-criptografada");
    }

    @Test
    void deveRealizarLoginComCredenciaisValidas() {

        when(clienteRepository.findByEmail(loginRequest.email()))
                .thenReturn(Optional.of(cliente));

        when(passwordEncoder.matches(
                loginRequest.senha(),
                "senha-criptografada"
        )).thenReturn(true);

        when(httpRequest.getSession(false)).thenReturn(null);
        when(httpRequest.getSession(true)).thenReturn(session);

        when(loginMapper.toResponseDTO(cliente))
                .thenReturn(loginResponse);

        LoginResponseDTO resultado = loginService.login(
                loginRequest,
                httpRequest
        );

        assertNotNull(resultado);
        assertEquals(loginResponse, resultado);

        verify(session).setAttribute("clienteId", clienteId);
        verify(httpRequest).getSession(true);
        verify(loginMapper).toResponseDTO(cliente);
    }

    @Test
    void deveReutilizarSessaoExistenteAlterandoSeuId() {

        when(clienteRepository.findByEmail(loginRequest.email()))
                .thenReturn(Optional.of(cliente));

        when(passwordEncoder.matches(
                loginRequest.senha(),
                "senha-criptografada"
        )).thenReturn(true);

        when(httpRequest.getSession(false)).thenReturn(session);

        when(loginMapper.toResponseDTO(cliente))
                .thenReturn(loginResponse);

        LoginResponseDTO resultado = loginService.login(
                loginRequest,
                httpRequest
        );

        assertNotNull(resultado);
        assertEquals(loginResponse, resultado);

        verify(httpRequest).changeSessionId();
        verify(session).setAttribute("clienteId", clienteId);
        verify(httpRequest, never()).getSession(true);
    }
}
