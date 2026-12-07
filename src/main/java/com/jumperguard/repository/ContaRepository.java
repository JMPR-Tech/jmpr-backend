package com.jumperguard.repository;

import com.jumperguard.model.Conta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ContaRepository extends JpaRepository<Conta, UUID> {
    Optional<Conta> findByClienteId(UUID clienteId);
    boolean existsByClienteId(UUID clienteId);
    boolean existsByNumeroConta(String numeroConta);
}
