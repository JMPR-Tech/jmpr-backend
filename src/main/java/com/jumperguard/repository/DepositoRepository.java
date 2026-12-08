package com.jumperguard.repository;

import com.jumperguard.model.Deposito;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface DepositoRepository extends JpaRepository<Deposito, UUID> {
    List<Deposito> findByContaId(UUID contaId);
}
