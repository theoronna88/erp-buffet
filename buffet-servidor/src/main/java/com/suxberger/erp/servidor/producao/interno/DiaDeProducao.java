package com.suxberger.erp.servidor.producao.interno;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.producao.LancamentoProducao;
import com.suxberger.erp.contrato.producao.ProducaoDoDia;
import com.suxberger.erp.contrato.producao.RegistrarProducao;
import com.suxberger.erp.contrato.producao.RegistrarSobra;
import com.suxberger.erp.contrato.producao.Sobra;
import com.suxberger.erp.servidor.acesso.AcessoApi;
import com.suxberger.erp.servidor.acesso.NomesDeAcesso;
import com.suxberger.erp.servidor.estoque.EstoqueApi;
import com.suxberger.erp.servidor.plataforma.Auditoria;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Produção do dia e sobras por cuba. Cada lançamento baixa os insumos pela ficha técnica, na mesma transação, e
 * guarda o valor baixado como custo.
 */
@Service
@Transactional
class DiaDeProducao {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");

    private final LancamentoRepository lancamentos;
    private final SobraRepository sobras;
    private final FichasTecnicas fichas;
    private final PreparacaoRepository preparacoes;
    private final EstoqueApi estoque;
    private final AcessoApi acesso;
    private final NomesDeAcesso nomes;
    private final Auditoria auditoria;
    private final Clock relogio;
    private final ZoneId fuso;

    DiaDeProducao(
            LancamentoRepository lancamentos,
            SobraRepository sobras,
            FichasTecnicas fichas,
            PreparacaoRepository preparacoes,
            EstoqueApi estoque,
            AcessoApi acesso,
            NomesDeAcesso nomes,
            Auditoria auditoria,
            Clock relogio,
            @Value("${buffet.fuso-horario}") String fuso) {
        this.lancamentos = lancamentos;
        this.sobras = sobras;
        this.fichas = fichas;
        this.preparacoes = preparacoes;
        this.estoque = estoque;
        this.acesso = acesso;
        this.nomes = nomes;
        this.auditoria = auditoria;
        this.relogio = relogio;
        this.fuso = ZoneId.of(fuso);
    }

    LancamentoProducao produzir(RegistrarProducao pedido) {
        Preparacao preparacao = fichas.buscar(pedido.preparacaoId());
        LancamentoDeProducao lancamento = lancamentos.save(LancamentoDeProducao.registrar(
                preparacao, pedido.data(), hoje(), pedido.kg(), operador(), relogio.instant()));
        BigDecimal custo = estoque.baixarParaProducao(
                lancamento.getId(),
                preparacao.consumoPara(lancamento.getKg()),
                "Produção de " + lancamento.getKg().stripTrailingZeros().toPlainString() + " kg de "
                        + preparacao.getNome() + " (" + DIA.format(lancamento.getData()) + ")");
        lancamento.definirCusto(custo);
        return paraDto(lancamento, Map.of(preparacao.getId(), preparacao.getNome()));
    }

    /** Cancela o lançamento errado e devolve os insumos ao estoque. As sobras do dia não podem passar do produzido. */
    LancamentoProducao cancelar(UUID id, String motivo) {
        LancamentoDeProducao lancamento = lancamentos
                .findById(id)
                .orElseThrow(() ->
                        new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Lançamento não encontrado."));
        lancamento.cancelar(motivo, operador(), acesso.autorizador(), relogio.instant());
        BigDecimal produzido = produzido(lancamento.getData(), lancamento.getPreparacaoId());
        BigDecimal sobrado = sobrado(lancamento.getData(), lancamento.getPreparacaoId());
        if (sobrado.compareTo(produzido) > 0) {
            throw LancamentoDeProducao.invalida(
                    "Sem este lançamento, as sobras registradas passariam do produzido: exclua as sobras antes.");
        }
        estoque.estornarProducao(id, "Cancelamento de produção: " + motivo.strip());
        auditoria.registrar(
                "CANCELAR_PRODUCAO",
                "LancamentoProducao",
                Optional.of(id),
                acesso.autorizador(),
                Map.of("kg", lancamento.getKg(), "custo", lancamento.getCusto(), "motivo", motivo.strip()));
        return paraDto(lancamento, nomesDasPreparacoes());
    }

    Sobra sobra(RegistrarSobra pedido) {
        Preparacao preparacao = fichas.buscar(pedido.preparacaoId());
        SobraDeCuba sobra = sobras.save(SobraDeCuba.registrar(
                pedido.data(),
                hoje(),
                preparacao,
                pedido.cuba(),
                pedido.kg(),
                pedido.destino(),
                produzido(pedido.data(), preparacao.getId()),
                sobrado(pedido.data(), preparacao.getId()),
                operador(),
                relogio.instant()));
        return paraDto(sobra, Map.of(preparacao.getId(), preparacao.getNome()));
    }

    void excluirSobra(UUID id) {
        SobraDeCuba sobra = sobras.findById(id)
                .orElseThrow(
                        () -> new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Sobra não encontrada."));
        auditoria.registrar(
                "EXCLUIR_SOBRA",
                "SobraDeCuba",
                Optional.of(id),
                acesso.autorizador(),
                Map.of(
                        "data", sobra.getData().toString(),
                        "cuba", sobra.getCuba(),
                        "kg", sobra.getKg(),
                        "destino", sobra.getDestino().name()));
        sobras.delete(sobra);
    }

    @Transactional(readOnly = true)
    ProducaoDoDia dia(LocalDate data) {
        Map<UUID, String> nomesDasPreparacoes = nomesDasPreparacoes();
        List<LancamentoDeProducao> doDia = lancamentos.findByDataOrderByRegistradoEmAsc(data);
        List<SobraDeCuba> sobrasDoDia = sobras.findByDataOrderByRegistradoEmAsc(data);
        Map<UUID, BigDecimal[]> totais = new LinkedHashMap<>();
        doDia.stream().filter(l -> !l.isCancelado()).forEach(l -> {
            BigDecimal[] t = totais.computeIfAbsent(l.getPreparacaoId(), p -> zeros());
            t[0] = t[0].add(l.getKg());
            t[1] = t[1].add(l.getCusto());
        });
        sobrasDoDia.forEach(s -> {
            BigDecimal[] t = totais.computeIfAbsent(s.getPreparacaoId(), p -> zeros());
            t[2] = t[2].add(s.getKg());
        });
        List<ProducaoDoDia.PorPreparacao> porPreparacao = totais.entrySet().stream()
                .map(e -> new ProducaoDoDia.PorPreparacao(
                        e.getKey(),
                        nomesDasPreparacoes.getOrDefault(e.getKey(), "—"),
                        e.getValue()[0],
                        e.getValue()[1],
                        e.getValue()[2]))
                .sorted((a, b) -> a.preparacao().compareToIgnoreCase(b.preparacao()))
                .toList();
        return new ProducaoDoDia(
                data,
                doDia.stream().map(l -> paraDto(l, nomesDasPreparacoes)).toList(),
                sobrasDoDia.stream().map(s -> paraDto(s, nomesDasPreparacoes)).toList(),
                porPreparacao);
    }

    LocalDate hoje() {
        return LocalDate.now(relogio.withZone(fuso));
    }

    private BigDecimal produzido(LocalDate data, UUID preparacao) {
        return lancamentos.findByDataOrderByRegistradoEmAsc(data).stream()
                .filter(l -> !l.isCancelado() && l.getPreparacaoId().equals(preparacao))
                .map(LancamentoDeProducao::getKg)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal sobrado(LocalDate data, UUID preparacao) {
        return sobras.findByDataAndPreparacaoId(data, preparacao).stream()
                .map(SobraDeCuba::getKg)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private Map<UUID, String> nomesDasPreparacoes() {
        return preparacoes.findAll().stream()
                .collect(Collectors.toMap(Preparacao::getId, Preparacao::getNome, (a, b) -> a));
    }

    private UUID operador() {
        return acesso.operadorAtual().orElseThrow();
    }

    private LancamentoProducao paraDto(LancamentoDeProducao l, Map<UUID, String> nomesDasPreparacoes) {
        return new LancamentoProducao(
                l.getId(),
                l.getData(),
                l.getPreparacaoId(),
                nomesDasPreparacoes.getOrDefault(l.getPreparacaoId(), "—"),
                l.getKg(),
                l.getCusto(),
                nomes.operador(l.getOperadorId()),
                l.getRegistradoEm(),
                l.isCancelado(),
                l.getMotivoCancelamento());
    }

    private Sobra paraDto(SobraDeCuba s, Map<UUID, String> nomesDasPreparacoes) {
        return new Sobra(
                s.getId(),
                s.getData(),
                s.getPreparacaoId(),
                nomesDasPreparacoes.getOrDefault(s.getPreparacaoId(), "—"),
                s.getCuba(),
                s.getKg(),
                s.getDestino(),
                nomes.operador(s.getOperadorId()),
                s.getRegistradoEm());
    }

    private static BigDecimal[] zeros() {
        return new BigDecimal[] {BigDecimal.ZERO.setScale(3), BigDecimal.ZERO.setScale(2), BigDecimal.ZERO.setScale(3)};
    }
}
