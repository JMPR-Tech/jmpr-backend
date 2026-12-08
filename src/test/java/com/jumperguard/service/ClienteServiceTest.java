package com.jumperguard.service;

import com.jumperguard.dto.ClienteRequestDTO;
import com.jumperguard.dto.ClienteResponseDTO;
import com.jumperguard.exception.ClienteNaoEncontradoException;
import com.jumperguard.exception.ContaJaExistenteException;
import com.jumperguard.exception.CpfJaCadastradoException;
import com.jumperguard.exception.EmailJaCadastradoException;
import com.jumperguard.mapper.ClienteMapper;
import com.jumperguard.model.Cliente;
import com.jumperguard.repository.ClienteRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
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

    @Mock
    private ContaService contaService;

    @InjectMocks
    private ClienteService clienteService;

    @Test
    void deveCadastrarClienteComSucesso() {
        UUID clienteId = UUID.randomUUID();

        ClienteRequestDTO dto = new ClienteRequestDTO(
                "Maria Silva",
                "52998224725",
                "maria@email.com",
                "11999999999",
                LocalDate.of(1995, 5, 10),
                "12345678",
                "São Paulo"
        );

        when(passwordEncoder.encode(dto.senha())).thenReturn("senhaCriptografada");
        when(clienteRepository.existsByCpf(dto.cpf())).thenReturn(false);
        when(clienteRepository.existsByEmail(dto.email())).thenReturn(false);
        when(clienteRepository.save(any(Cliente.class)))
                .thenAnswer(invocation -> {
                    Cliente cliente = invocation.getArgument(0);
                    cliente.setId(clienteId);
                    return cliente;
                });

        ClienteResponseDTO respostaEsperada = new ClienteResponseDTO(
                clienteId,
                "Maria Silva",
                "52998224725",
                "maria@email.com",
                "11999999999",
                LocalDate.of(1995, 5, 10),
                "São Paulo",
                LocalDateTime.now()
        );

        when(clienteMapper.toResponseDTO(any(Cliente.class))).thenReturn(respostaEsperada);

        ClienteResponseDTO resposta = clienteService.cadastrar(dto);

        assertEquals(clienteId, resposta.id());
        assertEquals("Maria Silva", resposta.nomeCompleto());
        assertEquals("52998224725", resposta.cpf());
        assertEquals("maria@email.com", resposta.email());

        verify(passwordEncoder).encode("12345678");

        InOrder ordem = inOrder(
                clienteRepository,
                contaService,
                clienteMapper
        );

        ordem.verify(clienteRepository).save(any(Cliente.class));
        ordem.verify(contaService)
                .criarConta(argThat(cliente ->
                        clienteId.equals(cliente.getId())
                ));
        ordem.verify(clienteMapper).toResponseDTO(any(Cliente.class));

        verify(contaService, times(1)).criarConta(any(Cliente.class));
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

        when(clienteRepository.existsByCpf(dto.cpf())).thenReturn(true);

        assertThrows(CpfJaCadastradoException.class, () -> clienteService.cadastrar(dto));

        verify(clienteRepository).existsByCpf(dto.cpf());
        verify(clienteRepository, never()).save(any(Cliente.class));
        verifyNoInteractions(contaService);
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

        when(clienteRepository.existsByCpf(dto.cpf())).thenReturn(false);
        when(clienteRepository.existsByEmail(dto.email())).thenReturn(true);

        assertThrows(EmailJaCadastradoException.class, () -> clienteService.cadastrar(dto));

        verify(clienteRepository).existsByEmail(dto.email());
        verify(clienteRepository, never()).save(any(Cliente.class));
        verifyNoInteractions(contaService);
    }

    @Test
    void deveLancarExcecaoQuandoClienteNaoEncontrado() {
        UUID id = UUID.randomUUID();

        when(clienteRepository.findById(id)).thenReturn(Optional.empty());

        assertThrows(ClienteNaoEncontradoException.class, () -> clienteService.buscar(id));

        verify(clienteRepository).findById(id);
        verify(clienteMapper, never()).toResponseDTO(any(Cliente.class));
        verifyNoInteractions(contaService);
    }

    @Test
    void deveAtualizarClienteComSucesso() {
        UUID id = UUID.randomUUID();
        Cliente cliente = new Cliente();

        cliente.setId(id);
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

        when(clienteRepository.findById(id)).thenReturn(Optional.of(cliente));
        when(clienteRepository.existsByEmail(dto.email())).thenReturn(false);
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

        when(clienteMapper.toResponseDTO(any(Cliente.class))).thenReturn(respostaEsperada);

        ClienteResponseDTO resposta = clienteService.atualizar(id, dto);

        assertEquals("Maria Silva Santos", resposta.nomeCompleto());
        assertEquals("maria.novo@email.com", resposta.email());
        assertEquals("11988888888", resposta.telefone());
        assertEquals("Campinas", resposta.endereco());

        verify(clienteRepository).save(cliente);
        verify(clienteMapper).toResponseDTO(cliente);
        verifyNoInteractions(contaService);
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

        when(clienteRepository.findById(id)).thenReturn(Optional.empty());

        assertThrows(ClienteNaoEncontradoException.class, () -> clienteService.atualizar(id, dto));

        verify(clienteRepository).findById(id);
        verify(clienteRepository, never()).save(any(Cliente.class));
        verifyNoInteractions(contaService);
    }

    @Test
    void devePropagarExcecaoQuandoFalharCriacaoDaConta() {
        UUID clienteId = UUID.randomUUID();

        ClienteRequestDTO dto = new ClienteRequestDTO(
                "Maria Silva",
                "52998224725",
                "maria@email.com",
                "11999999999",
                LocalDate.of(1995, 5, 10),
                "12345678",
                "São Paulo"
        );

        when(clienteRepository.existsByCpf(dto.cpf())).thenReturn(false);
        when(clienteRepository.existsByEmail(dto.email())).thenReturn(false);
        when(passwordEncoder.encode(dto.senha())).thenReturn("senhaCriptografada");
        when(clienteRepository.save(any(Cliente.class)))
                .thenAnswer(invocation -> {
                    Cliente cliente = invocation.getArgument(0);
                    cliente.setId(clienteId);
                    return cliente;
                });

        when(contaService.criarConta(any(Cliente.class)))
                .thenThrow(new ContaJaExistenteException("O cliente já possui uma conta digital."));

        ContaJaExistenteException excecao = assertThrows(
                ContaJaExistenteException.class,
                () -> clienteService.cadastrar(dto)
        );

        assertEquals("O cliente já possui uma conta digital.", excecao.getMessage());

        verify(clienteRepository).save(any(Cliente.class));
        verify(contaService).criarConta(argThat(cliente -> clienteId.equals(cliente.getId())));
        verifyNoInteractions(clienteMapper);
    }
}
