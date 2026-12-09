package com.jumperguard.service;

import com.jumperguard.exception.*;
import com.jumperguard.mapper.PixMapper;
import com.jumperguard.model.*;
import com.jumperguard.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PixServiceTest {
    @Mock TransacaoPixRepository transacaoPixRepository;
    @Mock ClienteRepository clienteRepository;
    @Mock ContaRepository contaRepository;
    @Mock ContaService contaService;
    @Mock PixMapper pixMapper;
    @Mock ClassificadorRisco classificadorRisco;
    @Mock MovimentacaoService movimentacaoService;
    @InjectMocks PixService service;
    private TransacaoPix pix;
    private Conta origem, destino;
    @BeforeEach void preparar() {
        origem = new Conta(); origem.setId(new UUID(0, 2));
        destino = new Conta(); destino.setId(new UUID(0, 1));
        pix = new TransacaoPix(); pix.setId(UUID.randomUUID());
        pix.setContaOrigem(origem); pix.setContaDestino(destino);
        pix.setValor(new BigDecimal("150.00"));
        pix.setStatus(StatusPix.AGUARDANDO_CONFIRMACAO);
        when(transacaoPixRepository.buscarPorIdComBloqueio(pix.getId())).thenReturn(Optional.of(pix));
    }
    private void prepararBloqueios() {
        when(contaRepository.findByIdForUpdate(origem.getId())).thenReturn(Optional.of(origem));
        when(contaRepository.findByIdForUpdate(destino.getId())).thenReturn(Optional.of(destino));
    }
    @Test void confirmaEmOrdemERegistraMovimentacoes() {
        prepararBloqueios();
        when(transacaoPixRepository.save(pix)).thenReturn(pix);
        service.confirmarPix(pix.getId());
        InOrder ordem = inOrder(contaRepository, contaService, transacaoPixRepository, movimentacaoService, pixMapper);
        ordem.verify(transacaoPixRepository).buscarPorIdComBloqueio(pix.getId());
        ordem.verify(contaRepository).findByIdForUpdate(destino.getId());
        ordem.verify(contaRepository).findByIdForUpdate(origem.getId());
        ordem.verify(contaService).debitar(origem.getId(), pix.getValor());
        ordem.verify(contaService).creditar(destino.getId(), pix.getValor());
        ordem.verify(transacaoPixRepository).save(pix);
        ordem.verify(movimentacaoService).registrarPix(pix);
        ordem.verify(pixMapper).toResponseDTO(pix);
        assertThat(pix.getStatus()).isEqualTo(StatusPix.CONCLUIDA);
        assertThat(pix.getDataHoraConfirmacao()).isNotNull();
    }
    @ParameterizedTest
    @EnumSource(value=StatusPix.class, names={"AGUARDANDO_CONFIRMACAO"}, mode=EnumSource.Mode.EXCLUDE)
    void rejeitaEstadoInvalido(StatusPix status) {
        pix.setStatus(status);
        assertThatThrownBy(() -> service.confirmarPix(pix.getId())).isInstanceOf(PixEstadoInvalidoException.class);
        verifyNoInteractions(contaService, contaRepository, movimentacaoService);
    }
    @Test void falhaNoDebitoNaoRegistraMovimentacao() {
        prepararBloqueios();
        doThrow(new SaldoInsuficienteException("Saldo insuficiente")).when(contaService).debitar(origem.getId(), pix.getValor());
        assertThatThrownBy(() -> service.confirmarPix(pix.getId())).isInstanceOf(SaldoInsuficienteException.class);
        verify(contaService, never()).creditar(any(), any());
        verifyNoInteractions(movimentacaoService);
    }
}
