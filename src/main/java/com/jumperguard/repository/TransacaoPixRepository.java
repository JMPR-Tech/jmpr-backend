
package com.jumperguard.repository;

import com.jumperguard.model.TransacaoPix;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.UUID;

@Repository
public interface TransacaoPixRepository extends JpaRepository<TransacaoPix, UUID> {

    @Query("""
        SELECT CASE WHEN COUNT(t) > 0 THEN true ELSE false END
        FROM TransacaoPix t
        WHERE t.contaOrigem.id = :contaOrigemId
          AND t.contaDestino.id = :contaDestinoId
          AND t.dataHoraSolicitacao < :dataReferencia
    """)
    boolean existeTransacaoAnterior(
            @Param("contaOrigemId") UUID contaOrigemId,
            @Param("contaDestinoId") UUID contaDestinoId,
            @Param("dataReferencia") LocalDateTime dataReferencia
    );

    @Query("""
        SELECT COUNT(t)
        FROM TransacaoPix t
        WHERE t.contaOrigem.id = :contaOrigemId
          AND t.dataHoraSolicitacao >= :inicio
          AND t.dataHoraSolicitacao < :fim
    """)
    long contarTransacoesUltimas24Horas(
            @Param("contaOrigemId") UUID contaOrigemId,
            @Param("inicio") LocalDateTime inicio,
            @Param("fim") LocalDateTime fim
    );
}
