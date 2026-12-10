package com.jumperguard.repository;

import com.jumperguard.model.Mensagem;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MensagemRepository extends JpaRepository<Mensagem, UUID> {

    List<Mensagem> findByConversaIdOrderByDataHoraAsc(UUID conversaId);

    List<Mensagem> findByConversaIdOrderByDataHoraDesc(UUID conversaId, Pageable pageable);
}