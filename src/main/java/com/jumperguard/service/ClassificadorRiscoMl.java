
package com.jumperguard.service;

import com.jumperguard.client.MlClient;
import com.jumperguard.dto.MlRequestDTO;
import com.jumperguard.dto.MlResponseDTO;
import com.jumperguard.exception.MlIntegracaoException;
import com.jumperguard.model.ClassificacaoRisco;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "ml.classificador",
        havingValue = "real"
)
public class ClassificadorRiscoMl implements ClassificadorRisco {

    private final MlClient mlClient;

    public ClassificadorRiscoMl(MlClient mlClient) {
        this.mlClient = mlClient;
    }

    @Override
    public ClassificacaoRisco classificar(MlRequestDTO request) {

        MlResponseDTO resposta = mlClient.analisarRisco(request);

        if (resposta == null || resposta.nivelRisco() == null
                || resposta.nivelRisco().isBlank()) {
            throw new MlIntegracaoException(
                    "A API de Machine Learning retornou uma resposta inválida."
            );
        }

        try {
            return ClassificacaoRisco.valueOf(
                    resposta.nivelRisco().trim().toUpperCase()
            );

        } catch (IllegalArgumentException exception) {
            throw new MlIntegracaoException(
                    "A API de Machine Learning retornou um nível de risco desconhecido.",
                    exception
            );
        }
    }
}
