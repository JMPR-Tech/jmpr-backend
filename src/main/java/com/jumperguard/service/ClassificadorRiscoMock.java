
package com.jumperguard.service;

import com.jumperguard.dto.MlRequestDTO;
import com.jumperguard.model.ClassificacaoRisco;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "ml.classificador",
        havingValue = "mock",
        matchIfMissing = true
)
public class ClassificadorRiscoMock implements ClassificadorRisco {

    private final ClassificacaoRisco classificacao;

    public ClassificadorRiscoMock(
            @Value("${pix.risco.mock:BAIXO}") String risco
    ) {
        this.classificacao = ClassificacaoRisco.valueOf(
                risco.trim().toUpperCase()
        );
    }

    @Override
    public ClassificacaoRisco classificar(MlRequestDTO request) {
        return classificacao;
    }
}
