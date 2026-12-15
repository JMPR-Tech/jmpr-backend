package com.jumperguard.service;

import com.jumperguard.dto.LoginRequestDTO;
import com.jumperguard.dto.LoginResponseDTO;
import com.jumperguard.exception.CredenciaisInvalidasException;
import com.jumperguard.exception.DadosLoginInvalidosException;
import com.jumperguard.mapper.LoginMapper;
import com.jumperguard.model.Cliente;
import com.jumperguard.repository.ClienteRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class LoginService {

    private final ClienteRepository clienteRepository;
    private final PasswordEncoder passwordEncoder;
    private final LoginMapper loginMapper;

    public LoginService(
            ClienteRepository clienteRepository,
            PasswordEncoder passwordEncoder,
            LoginMapper loginMapper
    ) {
        this.clienteRepository = clienteRepository;
        this.passwordEncoder = passwordEncoder;
        this.loginMapper = loginMapper;
    }

    @Transactional(readOnly = true)
    public LoginResponseDTO login(
            LoginRequestDTO request,
            HttpServletRequest httpRequest
    ) {
        validarDadosLogin(request);

        Cliente cliente = clienteRepository.findByEmail(request.email())
                .orElseThrow(() ->
                        new CredenciaisInvalidasException(
                                "E-mail ou senha inválidos."
                        )
                );

        validarSenha(request.senha(), cliente.getSenha());

        HttpSession session = httpRequest.getSession(false);

        if (session != null) {
            httpRequest.changeSessionId();
        } else {
            session = httpRequest.getSession(true);
        }

        session.setAttribute("clienteId", cliente.getId());

        return loginMapper.toResponseDTO(cliente);
    }

    private void validarDadosLogin(LoginRequestDTO request) {

        if (request == null) {
            throw new DadosLoginInvalidosException(
                    "Os dados de login devem ser informados."
            );
        }

        if (request.email() == null || request.email().isBlank()) {
            throw new DadosLoginInvalidosException(
                    "O e-mail deve ser informado."
            );
        }

        if (request.senha() == null || request.senha().isBlank()) {
            throw new DadosLoginInvalidosException(
                    "A senha deve ser informada."
            );
        }
    }

    private void validarSenha(
            String senhaInformada,
            String senhaArmazenada
    ) {
        if (senhaArmazenada == null
                || !passwordEncoder.matches(senhaInformada, senhaArmazenada)) {

            throw new CredenciaisInvalidasException(
                    "E-mail ou senha inválidos."
            );
        }
    }

    @Transactional(readOnly = true)
    public LoginResponseDTO buscarUsuarioAutenticado(HttpSession session) {

        if (session == null) {
            throw new CredenciaisInvalidasException(
                    "Nenhum cliente autenticado."
            );
        }

        Object clienteId = session.getAttribute("clienteId");

        if (!(clienteId instanceof UUID id)) {
            throw new CredenciaisInvalidasException(
                    "Sessão inválida ou expirada."
            );
        }

        Cliente cliente = clienteRepository.findById(id)
                .orElseThrow(() ->
                        new CredenciaisInvalidasException(
                                "Cliente da sessão não encontrado."
                        )
                );

        return loginMapper.toResponseDTO(cliente);
    }
}