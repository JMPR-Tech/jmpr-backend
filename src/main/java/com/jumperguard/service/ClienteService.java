package com.jumperguard.service;

import com.jumperguard.dto.ClienteRequestDTO;
import com.jumperguard.dto.ClienteResponseDTO;
import com.jumperguard.exception.ClienteNaoEncontradoException;
import com.jumperguard.exception.CpfJaCadastradoException;
import com.jumperguard.exception.EmailJaCadastradoException;
import com.jumperguard.mapper.ClienteMapper;
import com.jumperguard.model.Cliente;
import com.jumperguard.repository.ClienteRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class ClienteService {
    private final ClienteRepository clienteRepository;
    private final PasswordEncoder passwordEncoder;
    private final ClienteMapper clienteMapper;
    private final ContaService contaService;

    public ClienteService(
            ClienteRepository clienteRepository,
            PasswordEncoder passwordEncoder,
            ClienteMapper clienteMapper,
            ContaService contaService
    ) {
        this.clienteRepository = clienteRepository;
        this.passwordEncoder = passwordEncoder;
        this.clienteMapper = clienteMapper;
        this.contaService = contaService;
    }

    @Transactional
    public ClienteResponseDTO cadastrar(ClienteRequestDTO dto) {
        if (clienteRepository.existsByCpf(dto.cpf())) {
            throw new CpfJaCadastradoException("CPF já cadastrado.");
        }

        if (clienteRepository.existsByEmail(dto.email())) {
            throw new EmailJaCadastradoException("E-mail já cadastrado.");
        }

        Cliente cliente = new Cliente();

        cliente.setNomeCompleto(dto.nomeCompleto());
        cliente.setCpf(dto.cpf());
        cliente.setEmail(dto.email());
        cliente.setTelefone(dto.telefone());
        cliente.setDataNascimento(dto.dataNascimento());
        cliente.setSenha(passwordEncoder.encode(dto.senha()));
        cliente.setEndereco(dto.endereco());
        cliente.setDataCriacao(LocalDateTime.now());

        Cliente clienteSalvo = clienteRepository.save(cliente);
        contaService.criarConta(clienteSalvo);

        return clienteMapper.toResponseDTO(clienteSalvo);
    }

    public List<ClienteResponseDTO> listar() {
        return clienteRepository.findAll()
                .stream()
                .map(clienteMapper::toResponseDTO)
                .toList();
    }

    public ClienteResponseDTO buscar(UUID id) {
        Cliente cliente = clienteRepository.findById(id)
                .orElseThrow(() -> new ClienteNaoEncontradoException("Cliente não encontrado."));

        return clienteMapper.toResponseDTO(cliente);
    }

    public ClienteResponseDTO atualizar(UUID id, ClienteRequestDTO dto) {
        Cliente cliente = clienteRepository.findById(id)
                .orElseThrow(() -> new ClienteNaoEncontradoException("Cliente não encontrado."));

        if (!cliente.getEmail().equals(dto.email()) && clienteRepository.existsByEmail(dto.email())) {
            throw new EmailJaCadastradoException("E-mail já cadastrado.");
        }

        cliente.setNomeCompleto(dto.nomeCompleto());
        cliente.setEmail(dto.email());
        cliente.setTelefone(dto.telefone());
        cliente.setDataNascimento(dto.dataNascimento());
        cliente.setEndereco(dto.endereco());

        Cliente clienteAtualizado = clienteRepository.save(cliente);

        return clienteMapper.toResponseDTO(clienteAtualizado);
    }
}
