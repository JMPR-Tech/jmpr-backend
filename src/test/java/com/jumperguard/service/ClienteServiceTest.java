
package com.jumperguard.service;

import com.jumperguard.dto.ClienteRequestDTO;
import com.jumperguard.dto.ClienteResponseDTO;
import com.jumperguard.exception.ClienteNaoEncontradoException;
import com.jumperguard.exception.CpfJaCadastradoException;
import com.jumperguard.exception.EmailJaCadastradoException;
import com.jumperguard.mapper.ClienteMapper;
import com.jumperguard.model.Cliente;
import com.jumperguard.repository.ClienteRepository;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClienteServiceTest {

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private ClienteMapper clienteMapper;

    @InjectMocks
    private ClienteService clienteService;

    @Test
    void deveCadastrarClienteComSucesso() {

        ClienteRequestDTO dto = new ClienteRequestDTO(
                "Maria Silva",
                "52998224725",
                "maria@email.com",
                "11999999999",
                LocalDate.of(1995, 5, 10),
                "12345678",
                "São Paulo"
        );

        when(passwordEncoder.encode(dto.senha()))
                .thenReturn("senhaCriptografada");

        when(clienteRepository.existsByCpf(dto.cpf()))
                .thenReturn(false);

        when(clienteRepository.existsByEmail(dto.email()))
                .thenReturn(false);

        when(clienteRepository.save(any(Cliente.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ClienteResponseDTO respostaEsperada = new ClienteResponseDTO(
                UUID.randomUUID(),
                "Maria Silva",
                "52998224725",
                "maria@email.com",
                "11999999999",
                LocalDate.of(1995, 5, 10),
                "São Paulo",
                LocalDateTime.now()
        );

        when(clienteMapper.toResponseDTO(any(Cliente.class)))
                .thenReturn(respostaEsperada);

        ClienteResponseDTO resposta = clienteService.cadastrar(dto);

        assertEquals("Maria Silva", resposta.nomeCompleto());
        assertEquals("52998224725", resposta.cpf());
        assertEquals("maria@email.com", resposta.email());

        verify(clienteRepository).save(any(Cliente.class));
        verify(passwordEncoder).encode("12345678");
        verify(clienteMapper).toResponseDTO(any(Cliente.class));
    }

    @Test
    void deveLancarExcecaoQuandoCpfJaCadastrado() {

        ClienteRequestDTO dto = new ClienteRequestDTO(
                "Maria Silva",
                "52998224725",
                "maria@email.com",
                "11999999999",
                LocalDate.of(1995, 5, 10),
                "12345678",
                "São Paulo"
        );

        when(clienteRepository.existsByCpf(dto.cpf()))
                .thenReturn(true);

        assertThrows(
                CpfJaCadastradoException.class,
                () -> clienteService.cadastrar(dto)
        );

        verify(clienteRepository).existsByCpf(dto.cpf());

        verify(clienteRepository, never()).save(any(Cliente.class));
    }

    @Test
    void deveLancarExcecaoQuandoEmailJaCadastrado() {

        ClienteRequestDTO dto = new ClienteRequestDTO(
                "Maria Silva",
                "52998224725",
                "maria@email.com",
                "11999999999",
                LocalDate.of(1995, 5, 10),
                "12345678",
                "São Paulo"
        );

        when(clienteRepository.existsByCpf(dto.cpf()))
                .thenReturn(false);

        when(clienteRepository.existsByEmail(dto.email()))
                .thenReturn(true);

        assertThrows(
                EmailJaCadastradoException.class,
                () -> clienteService.cadastrar(dto)
        );

        verify(clienteRepository).existsByEmail(dto.email());

        verify(clienteRepository, never()).save(any(Cliente.class));
    }

    @Test
    void deveLancarExcecaoQuandoClienteNaoEncontrado() {

        UUID id = UUID.randomUUID();

        when(clienteRepository.findById(id))
                .thenReturn(Optional.empty());

        assertThrows(
                ClienteNaoEncontradoException.class,
                () -> clienteService.buscar(id)
        );

        verify(clienteRepository).findById(id);

        verify(clienteMapper, never()).toResponseDTO(any(Cliente.class));
    }

    @Test
    void deveAtualizarClienteComSucesso() {

        UUID id = UUID.randomUUID();

        Cliente cliente = new Cliente();
        cliente.setNomeCompleto("Maria Silva");
        cliente.setCpf("52998224725");
        cliente.setEmail("maria@email.com");
        cliente.setTelefone("11999999999");
        cliente.setDataNascimento(LocalDate.of(1995, 5, 10));
        cliente.setEndereco("São Paulo");

        ClienteRequestDTO dto = new ClienteRequestDTO(
                "Maria Silva Santos",
                "52998224725",
                "maria.novo@email.com",
                "11988888888",
                LocalDate.of(1995, 5, 10),
                "12345678",
                "Campinas"
        );

        when(clienteRepository.findById(id))
                .thenReturn(Optional.of(cliente));

        when(clienteRepository.existsByEmail(dto.email()))
                .thenReturn(false);

        when(clienteRepository.save(any(Cliente.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ClienteResponseDTO respostaEsperada = new ClienteResponseDTO(
                id,
                "Maria Silva Santos",
                "52998224725",
                "maria.novo@email.com",
                "11988888888",
                LocalDate.of(1995, 5, 10),
                "Campinas",
                LocalDateTime.now()
        );

        when(clienteMapper.toResponseDTO(any(Cliente.class)))
                .thenReturn(respostaEsperada);

        ClienteResponseDTO resposta = clienteService.atualizar(id, dto);

        assertEquals("Maria Silva Santos", resposta.nomeCompleto());
        assertEquals("maria.novo@email.com", resposta.email());
        assertEquals("11988888888", resposta.telefone());
        assertEquals("Campinas", resposta.endereco());

        verify(clienteRepository).save(cliente);
        verify(clienteMapper).toResponseDTO(cliente);
    }

    @Test
    void deveLancarExcecaoQuandoAtualizarClienteInexistente() {

        UUID id = UUID.randomUUID();

        ClienteRequestDTO dto = new ClienteRequestDTO(
                "Maria Silva",
                "52998224725",
                "maria@email.com",
                "11999999999",
                LocalDate.of(1995, 5, 10),
                "12345678",
                "São Paulo"
        );

        when(clienteRepository.findById(id))
                .thenReturn(Optional.empty());

        assertThrows(
                ClienteNaoEncontradoException.class,
                () -> clienteService.atualizar(id, dto)
        );

        verify(clienteRepository).findById(id);

        verify(clienteRepository, never()).save(any(Cliente.class));
    }
}
