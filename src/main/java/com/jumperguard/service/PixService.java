
package com.jumperguard.service;

import com.jumperguard.dto.MlRequestDTO;
import com.jumperguard.dto.PixRequestDTO;
import com.jumperguard.dto.PixVerificacaoRequestDTO;
import com.jumperguard.exception.PixEstadoInvalidoException;
import com.jumperguard.exception.PixNaoEncontradoException;
import com.jumperguard.mapper.PixMapper;

import com.jumperguard.model.*;
import com.jumperguard.repository.ClienteRepository;
import com.jumperguard.repository.ContaRepository;
import com.jumperguard.repository.TransacaoPixRepository;
import org.springframework.stereotype.Service;
import com.jumperguard.dto.PixResponseDTO;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class PixService {

    private final TransacaoPixRepository transacaoPixRepository;
    private final ClienteRepository clienteRepository;
    private final ContaRepository contaRepository;
    private final ContaService contaService;
    private final PixMapper pixMapper;
    private final ClassificadorRisco classificadorRisco;

    public PixService(
            TransacaoPixRepository transacaoPixRepository, ClienteRepository clienteRepository, ContaRepository contaRepository, ContaService contaService,
            PixMapper pixMapper, ClassificadorRisco classificadorRisco
    ) {
        this.transacaoPixRepository = transacaoPixRepository;
        this.clienteRepository = clienteRepository;
        this.contaRepository = contaRepository;
        this.contaService = contaService;
        this.pixMapper = pixMapper;
        this.classificadorRisco = classificadorRisco;
    }



    private Cliente buscarDestinatario(
            TipoChavePix tipoChavePix,
            String chavePix
    ) {
        String chaveNormalizada = normalizarChavePix(chavePix);

        Optional<Cliente> destinatario = switch (tipoChavePix) {
            case CPF -> clienteRepository.findByCpf(chaveNormalizada);
            case EMAIL -> clienteRepository.findByEmail(chaveNormalizada);
            case CELULAR -> clienteRepository.findByTelefone(chaveNormalizada);
        };

        return destinatario.orElseThrow(() ->
                new IllegalArgumentException(
                        "Destinatário não encontrado para a chave Pix informada."
                )
        );
    }

    private Conta buscarContaDestinatario(Cliente destinatario) {
        return contaRepository.findByClienteId(destinatario.getId())
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "O destinatário não possui uma conta cadastrada."
                        )
                );
    }


    private void validarContaAtiva(Conta conta) {
        if (conta.getStatus() != StatusConta.ATIVA) {
            throw new IllegalArgumentException(
                    "A conta " + conta.getId() + " não está ativa."
            );
        }
    }


    private void validarContasDiferentes(
            Conta contaOrigem,
            Conta contaDestino
    ) {
        if (contaOrigem.getId().equals(contaDestino.getId())) {
            throw new IllegalArgumentException(
                    "Não é permitido realizar um Pix para a própria conta."
            );
        }
    }


    private void validarSaldoDisponivel(
            Conta contaOrigem,
            BigDecimal valor
    ) {
        if (contaOrigem.getSaldo().compareTo(valor) < 0) {
            throw new IllegalArgumentException(
                    "Saldo insuficiente para realizar o Pix."
            );
        }
    }

    private void validarValor(BigDecimal valor) {
        if (valor == null || valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "O valor do Pix deve ser maior que zero."
            );
        }
    }

    private String normalizarChavePix(String chavePix) {
        if (chavePix == null || chavePix.isBlank()) {
            throw new IllegalArgumentException(
                    "A chave Pix deve ser informada."
            );
        }

        return chavePix.trim();
    }

    private void validarTipoChavePix(TipoChavePix tipoChavePix) {
        if (tipoChavePix == null) {
            throw new IllegalArgumentException(
                    "O tipo da chave Pix deve ser informado."
            );
        }
    }

    private void validarSolicitacaoPix(PixRequestDTO dto) {
        if (dto == null) {
            throw new IllegalArgumentException(
                    "Os dados da solicitação Pix devem ser informados."
            );
        }

        validarTipoChavePix(dto.tipoChavePix());
        validarValor(dto.valor());

        String chaveNormalizada = normalizarChavePix(dto.chavePix());

        Conta contaOrigem = buscarContaOrigem(dto.contaOrigemId());

        Conta contaDestino = buscarContaDestinatario(
                buscarDestinatario(dto.tipoChavePix(), chaveNormalizada)
        );

        validarContaAtiva(contaOrigem);
        validarContaAtiva(contaDestino);
        validarContasDiferentes(contaOrigem, contaDestino);
        validarSaldoDisponivel(contaOrigem, dto.valor());
    }

    private Conta buscarContaOrigem(UUID contaOrigemId) {
        return contaRepository.findById(contaOrigemId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Conta de origem não encontrada."
                        )
                );
    }

    private ClassificacaoRisco classificarRisco(MlRequestDTO request) {
        return classificadorRisco.classificar(request);
    }


    @Transactional
    public PixResponseDTO solicitarPix(PixRequestDTO dto) {

        validarSolicitacaoPix(dto);

        Conta contaOrigem = buscarContaOrigem(dto.contaOrigemId());

        Cliente destinatario = buscarDestinatario(
                dto.tipoChavePix(),
                dto.chavePix()
        );

        Conta contaDestino = buscarContaDestinatario(destinatario);

        LocalDateTime agora = LocalDateTime.now();

        MlRequestDTO requisicaoMl = montarMlRequestDTO(
                dto,
                contaOrigem,
                contaDestino,
                agora
        );

        ClassificacaoRisco classificacao = classificarRisco(requisicaoMl);

        TransacaoPix transacao = new TransacaoPix();

        transacao.setContaOrigem(contaOrigem);
        transacao.setContaDestino(contaDestino);
        transacao.setValor(dto.valor());
        transacao.setDescricao(dto.descricao());
        transacao.setTipoChavePix(dto.tipoChavePix());
        transacao.setChavePixMascarada(
                mascararChavePix(dto.tipoChavePix(), dto.chavePix())
        );
        transacao.setClassificacaoRisco(classificacao);

        boolean avisoHorarioProtecao =
                verificarAvisoHorarioProtecao(contaOrigem);

        transacao.setAvisoHorarioProtecao(avisoHorarioProtecao);

        if (classificacao == ClassificacaoRisco.BAIXO) {
            transacao.setStatus(StatusPix.AGUARDANDO_CONFIRMACAO);
        } else {
            transacao.setStatus(StatusPix.AGUARDANDO_VERIFICACAO);
        }

        TransacaoPix transacaoSalva =
                transacaoPixRepository.save(transacao);

        return pixMapper.toResponseDTO(transacaoSalva);
    }


    private String mascararChavePix(TipoChavePix tipo, String chave) {

        String chaveNormalizada = normalizarChavePix(chave);

        return switch (tipo) {
            case CPF -> "***.***.***-" +
                    chaveNormalizada.substring(chaveNormalizada.length() - 2);

            case EMAIL -> {
                int indiceArroba = chaveNormalizada.indexOf("@");

                if (indiceArroba <= 0) {
                    throw new IllegalArgumentException("E-mail inválido.");
                }

                yield chaveNormalizada.charAt(0)
                        + "***"
                        + chaveNormalizada.substring(indiceArroba);
            }

            case CELULAR -> "***" +
                    chaveNormalizada.substring(chaveNormalizada.length() - 4);
        };
    }

    @Transactional
    public PixResponseDTO confirmarPix(UUID id) {

        TransacaoPix transacao = transacaoPixRepository.findById(id)
                .orElseThrow(() ->
                        new PixNaoEncontradoException("Transação Pix não encontrada.")
                );

        if (transacao.getStatus() != StatusPix.AGUARDANDO_CONFIRMACAO) {
            throw new PixEstadoInvalidoException(
                    "Somente Pix aguardando confirmação podem ser confirmados."
            );
        }

        contaService.debitar(
                transacao.getContaOrigem().getId(),
                transacao.getValor()
        );

        contaService.creditar(
                transacao.getContaDestino().getId(),
                transacao.getValor()
        );

        transacao.setStatus(StatusPix.CONCLUIDA);
        transacao.setDataHoraConfirmacao(java.time.LocalDateTime.now());

        TransacaoPix transacaoAtualizada =
                transacaoPixRepository.save(transacao);

        return pixMapper.toResponseDTO(transacaoAtualizada);
    }

    @Transactional
    public PixResponseDTO verificarPix(
            UUID id,
            PixVerificacaoRequestDTO request
    ) {
        TransacaoPix transacao = transacaoPixRepository.findById(id)
                .orElseThrow(() ->
                        new PixNaoEncontradoException("Transação Pix não encontrada.")
                );

        if (transacao.getStatus() != StatusPix.AGUARDANDO_VERIFICACAO) {
            throw new PixEstadoInvalidoException(
                    "Somente Pix aguardando verificação podem ser analisados."
            );
        }

        if (request.decisao() == DecisaoVerificacaoPix.APROVAR) {
            transacao.setStatus(StatusPix.AGUARDANDO_CONFIRMACAO);
        } else {
            transacao.setStatus(StatusPix.CANCELADA);
        }

        transacao.setDataHoraVerificacao(LocalDateTime.now());

        TransacaoPix transacaoAtualizada =
                transacaoPixRepository.save(transacao);

        return pixMapper.toResponseDTO(transacaoAtualizada);
    }

    private boolean verificarAvisoHorarioProtecao(Conta conta) {

        if (!conta.isModoProtecaoAtivo()) {
            return false;
        }

        LocalTime agora = LocalTime.now();
        LocalTime inicio = conta.getHorarioProtecaoInicio();
        LocalTime fim = conta.getHorarioProtecaoFim();

        boolean dentroDoHorarioPermitido;

        if (inicio.isBefore(fim)) {
            dentroDoHorarioPermitido =
                    !agora.isBefore(inicio) && agora.isBefore(fim);
        } else {
            dentroDoHorarioPermitido =
                    !agora.isBefore(inicio) || agora.isBefore(fim);
        }

        return !dentroDoHorarioPermitido;
    }

    private MlRequestDTO montarMlRequestDTO(
            PixRequestDTO dto,
            Conta contaOrigem,
            Conta contaDestino,
            LocalDateTime agora
    ) {
        Cliente clienteOrigem = contaOrigem.getCliente();

        LocalDate dataNascimento = clienteOrigem.getDataNascimento();

        if (dataNascimento == null || dataNascimento.isAfter(agora.toLocalDate())) {
            throw new IllegalStateException(
                    "A data de nascimento do cliente de origem é inválida."
            );
        }

        int idadeCliente = Period.between(
                dataNascimento,
                agora.toLocalDate()
        ).getYears();

        boolean possuiTransacaoAnterior =
                transacaoPixRepository.existeTransacaoAnterior(
                        contaOrigem.getId(),
                        contaDestino.getId(),
                        agora
                );

        String destinoNovo = possuiTransacaoAnterior ? "nao" : "sim";

        long transacoesAnteriores =
                transacaoPixRepository.contarTransacoesUltimas24Horas(
                        contaOrigem.getId(),
                        agora.minusHours(24),
                        agora
                );

        int transacoes24h = Math.toIntExact(transacoesAnteriores + 1);

        // Idade da conta de destino em dias
        Long idadeContaDestinoDias = null;

        if (contaDestino.getDataCriacao() != null) {
            idadeContaDestinoDias = ChronoUnit.DAYS.between(
                    contaDestino.getDataCriacao(),
                    agora
            );
        }

        return new MlRequestDTO(
                idadeCliente,
                contaOrigem.getTipo().name().toLowerCase(Locale.ROOT),
                "transferencia",
                "pix",
                null,
                dto.valor(),
                contaOrigem.getSaldo(),
                destinoNovo,
                idadeContaDestinoDias,
                transacoes24h
        );
    }




}
