package com.jumperguard.repository;

import com.jumperguard.model.Conta;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface ContaRepository extends JpaRepository<Conta, UUID> {
    Optional<Conta> findByClienteId(UUID clienteId);
    boolean existsByClienteId(UUID clienteId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Conta c WHERE c.id = :id")
    Optional<Conta> findByIdForUpdate(@Param("id") UUID id);

    @Modifying(flushAutomatically = true)
    @Query(value = """
            INSERT INTO contas (
                id,
                numero_conta,
                tipo,
                status,
                saldo,
                cliente_id,
                data_criacao
            )
            VALUES (
                :id,
                :numeroConta,
                :tipo,
                :status,
                :saldo,
                :clienteId,
                :dataCriacao
            )
            ON CONFLICT (numero_conta) DO NOTHING
            """, nativeQuery = true)
    int inserirContaSeNumeroDisponivel(
            @Param("id") UUID id,
            @Param("numeroConta") String numeroConta,
            @Param("tipo") String tipo,
            @Param("status") String status,
            @Param("saldo") BigDecimal saldo,
            @Param("clienteId") UUID clienteId,
            @Param("dataCriacao") LocalDateTime dataCriacao
    );
}