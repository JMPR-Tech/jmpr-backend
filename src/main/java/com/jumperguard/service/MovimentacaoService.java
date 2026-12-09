package com.jumperguard.service;

import com.jumperguard.dto.MovimentacaoResponseDTO;
import com.jumperguard.exception.ContaNaoEncontradaException;
import com.jumperguard.exception.MovimentacaoNaoEncontradaException;
import com.jumperguard.exception.PeriodoConsultaInvalidoException;
import com.jumperguard.exception.ValorMovimentacaoInvalidoException;
import com.jumperguard.mapper.MovimentacaoMapper;
import com.jumperguard.model.Conta;
import com.jumperguard.model.Movimentacao;
import com.jumperguard.model.NaturezaMovimentacao;
import com.jumperguard.model.StatusPix;
import com.jumperguard.model.TipoMovimentacao;
import com.jumperguard.model.TransacaoPix;
import com.jumperguard.repository.ContaRepository;
import com.jumperguard.repository.MovimentacaoRepository;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class MovimentacaoService {
    private static final BigDecimal VALOR_MAXIMO = new BigDecimal("99999999999999999.99");

    private final MovimentacaoRepository movimentacaoRepository;
    private final ContaRepository contaRepository;
    private final MovimentacaoMapper movimentacaoMapper;

    public MovimentacaoService(
            MovimentacaoRepository movimentacaoRepository,
            ContaRepository contaRepository,
            MovimentacaoMapper movimentacaoMapper
    ) {
        this.movimentacaoRepository = movimentacaoRepository;
        this.contaRepository = contaRepository;
        this.movimentacaoMapper = movimentacaoMapper;
    }

    @Transactional(readOnly = true)
    public List<MovimentacaoResponseDTO> listar(
            UUID contaId,
            TipoMovimentacao tipo,
            LocalDate dataInicio,
            LocalDate dataFim
    ) {
        validarContaExistente(contaId);
        validarPeriodo(dataInicio, dataFim);

        Specification<Movimentacao> filtros =
                (root, query, cb) ->
                        cb.equal(root.get("conta").get("id"), contaId);

        if (tipo != null) {
            filtros = filtros.and(
                    (root, query, cb) ->
                            cb.equal(root.get("tipo"), tipo));
        }

        if (dataInicio != null) {
            filtros = filtros.and(
                    (root, query, cb) ->
                            cb.greaterThanOrEqualTo(root.<LocalDateTime>get("dataHora"), dataInicio.atStartOfDay())
            );
        }

        if (dataFim != null) {
            filtros = filtros.and(
                    (root, query, cb) ->
                            cb.lessThan(root.<LocalDateTime>get("dataHora"), dataFim.plusDays(1).atStartOfDay())
            );
        }

        Sort ordenacao = Sort.by(
                Sort.Order.desc("dataHora"),
                Sort.Order.desc("id")
        );

        return movimentacaoRepository
                .findAll(filtros, ordenacao)
                .stream()
                .map(movimentacaoMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public MovimentacaoResponseDTO buscarPorId(UUID id, UUID contaId) {
        validarContaExistente(contaId);

        Movimentacao movimentacao = movimentacaoRepository
                .findByIdAndContaId(id, contaId)
                .orElseThrow(() -> new MovimentacaoNaoEncontradaException("Movimentação não encontrada."));

        return movimentacaoMapper.toResponse(movimentacao);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(
            UUID contaId,
            TipoMovimentacao tipo,
            String descricao,
            BigDecimal valor,
            LocalDateTime dataHora
    ) {
        if (tipo == null) {
            throw new ValorMovimentacaoInvalidoException("O tipo da movimentação deve ser informado.");
        }

        if (tipo != TipoMovimentacao.DEPOSITO) {
            throw new ValorMovimentacaoInvalidoException("Movimentações Pix devem estar vinculadas a uma transação Pix.");
        }

        persistirMovimentacao(
                contaId,
                tipo,
                descricao,
                valor,
                dataHora,
                null
        );
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void registrarPix(TransacaoPix transacaoPix) {
        if (transacaoPix == null || transacaoPix.getId() == null) {
            throw new ValorMovimentacaoInvalidoException("A transação Pix deve ser informada.");
        }

        if (transacaoPix.getStatus() != StatusPix.CONCLUIDA) {
            throw new ValorMovimentacaoInvalidoException("Somente transações Pix concluídas podem gerar movimentações financeiras.");
        }

        if (transacaoPix.getDataHoraConfirmacao() == null) {
            throw new ValorMovimentacaoInvalidoException(
                    "A data e hora da confirmação do Pix devem ser informadas.");
        }

        Conta contaOrigem = transacaoPix.getContaOrigem();
        Conta contaDestino = transacaoPix.getContaDestino();

        if (contaOrigem == null || contaDestino == null) {
            throw new ValorMovimentacaoInvalidoException("As contas de origem e destino do Pix devem ser informadas.");
        }

        validarContaId(contaOrigem.getId());
        validarContaId(contaDestino.getId());

        if (contaOrigem.getId().equals(contaDestino.getId())) {
            throw new ValorMovimentacaoInvalidoException("As contas de origem e destino do Pix devem ser diferentes.");
        }

        BigDecimal valor = transacaoPix.getValor();
        LocalDateTime dataHora = transacaoPix.getDataHoraConfirmacao();
        String descricao = transacaoPix.getDescricao();

        if (descricao == null || descricao.isBlank()) {
            descricao = "Transferência Pix";
        }

        persistirMovimentacao(
                contaOrigem.getId(),
                TipoMovimentacao.PIX_ENVIADO,
                descricao,
                valor,
                dataHora,
                transacaoPix
        );

        persistirMovimentacao(
                contaDestino.getId(),
                TipoMovimentacao.PIX_RECEBIDO,
                descricao,
                valor,
                dataHora,
                transacaoPix
        );
    }

    private void persistirMovimentacao(
            UUID contaId,
            TipoMovimentacao tipo,
            String descricao,
            BigDecimal valor,
            LocalDateTime dataHora,
            TransacaoPix transacaoPix
    ) {
        BigDecimal valorValidado = validarValor(valor);

        if (tipo == null) {
            throw new ValorMovimentacaoInvalidoException("O tipo da movimentação deve ser informado.");
        }

        if (dataHora == null) {
            throw new ValorMovimentacaoInvalidoException("A data e hora da movimentação devem ser informadas.");
        }

        if (descricao != null && descricao.length() > 255) {
            throw new ValorMovimentacaoInvalidoException("A descrição deve possuir no máximo 255 caracteres.");
        }

        validarContaId(contaId);

        Conta conta = contaRepository.findById(contaId)
                .orElseThrow(() -> new ContaNaoEncontradaException("Conta não encontrada."));

        NaturezaMovimentacao natureza = switch (tipo) {
            case DEPOSITO, PIX_RECEBIDO -> NaturezaMovimentacao.ENTRADA;
            case PIX_ENVIADO -> NaturezaMovimentacao.SAIDA;
        };

        Movimentacao movimentacao = new Movimentacao(
                conta,
                tipo,
                natureza,
                descricao,
                valorValidado,
                dataHora,
                transacaoPix
        );

        movimentacaoRepository.save(movimentacao);
    }

    private void validarContaId(UUID contaId) {
        if (contaId == null) {
            throw new ValorMovimentacaoInvalidoException("O identificador da conta deve ser informado.");
        }
    }

    private void validarContaExistente(UUID contaId) {
        validarContaId(contaId);

        if (!contaRepository.existsById(contaId)) {
            throw new ContaNaoEncontradaException("Conta não encontrada.");
        }
    }

    private void validarPeriodo(LocalDate dataInicio, LocalDate dataFim) {
        if (dataInicio != null && dataFim != null && dataInicio.isAfter(dataFim)) {
            throw new PeriodoConsultaInvalidoException("A data inicial não pode ser posterior à data final.");
        }

        if ((dataInicio != null
                && (dataInicio.getYear() < 1
                || dataInicio.getYear() > 9999))
                || (dataFim != null
                && (dataFim.getYear() < 1
                || dataFim.getYear() > 9999))) {

            throw new PeriodoConsultaInvalidoException("O período informado está fora do intervalo suportado.");
        }
    }

    private BigDecimal validarValor(BigDecimal valor) {
        if (valor == null) {
            throw new ValorMovimentacaoInvalidoException("O valor da movimentação deve ser informado.");
        }

        if (valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValorMovimentacaoInvalidoException("O valor da movimentação deve ser maior que zero.");
        }

        if (valor.compareTo(VALOR_MAXIMO) > 0) {
            throw new ValorMovimentacaoInvalidoException("O valor da movimentação ultrapassa o limite suportado.");
        }

        try {
            return valor.setScale(2, RoundingMode.UNNECESSARY);

        } catch (ArithmeticException ex) {
            throw new ValorMovimentacaoInvalidoException("O valor da movimentação deve possuir no máximo duas casas decimais significativas.");
        }
    }
}