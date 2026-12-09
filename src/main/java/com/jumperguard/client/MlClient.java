
package com.jumperguard.client;

import com.jumperguard.dto.MlRequestDTO;
import com.jumperguard.dto.MlResponseDTO;
import com.jumperguard.exception.MlIntegracaoException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class MlClient {

    private final RestClient restClient;

    public MlClient(
            RestClient.Builder builder,
            @Value("${ml.api.url}") String mlApiUrl
    ) {
        this.restClient = builder
                .baseUrl(mlApiUrl)
                .build();
    }

    public MlResponseDTO analisarRisco(MlRequestDTO request) {

        try {
            return restClient.post()
                    .uri("/api/v1/analise-risco")
                    .body(request)
                    .retrieve()
                    .body(MlResponseDTO.class);

        } catch (RestClientException exception) {
            throw new MlIntegracaoException(
                    "Falha na comunicação com a API de Machine Learning.",
                    exception
            );
        }
    }
}
