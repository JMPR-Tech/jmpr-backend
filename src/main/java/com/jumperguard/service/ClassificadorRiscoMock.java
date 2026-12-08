
package com.jumperguard.service;

import com.jumperguard.model.ClassificacaoRisco;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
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
    public ClassificacaoRisco classificar() {
        return classificacao;
    }
}
