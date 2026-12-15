
package com.jumperguard.controller;

import com.jumperguard.dto.LoginRequestDTO;
import com.jumperguard.dto.LoginResponseDTO;
import com.jumperguard.service.LoginService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class LoginController {

    private final LoginService loginService;

    public LoginController(LoginService loginService) {
        this.loginService = loginService;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponseDTO> login(
            @RequestBody LoginRequestDTO request,
            HttpServletRequest httpRequest
    ) {
        LoginResponseDTO response = loginService.login(request, httpRequest);

        return ResponseEntity.ok(response);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest httpRequest) {

        HttpSession session = httpRequest.getSession(false);

        if (session != null) {
            session.invalidate();
        }

        return ResponseEntity.noContent().build();
    }


    @GetMapping("/me")
    public ResponseEntity<LoginResponseDTO> buscarUsuarioAutenticado(
            HttpServletRequest httpRequest
    ) {
        HttpSession session = httpRequest.getSession(false);

        LoginResponseDTO response =
                loginService.buscarUsuarioAutenticado(session);

        return ResponseEntity.ok(response);
    }

}
