
package com.jumperguard.service;

import com.jumperguard.dto.MlRequestDTO;
import com.jumperguard.model.ClassificacaoRisco;

public interface ClassificadorRisco {

    ClassificacaoRisco classificar(MlRequestDTO request);

}
