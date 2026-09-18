package com.suxberger.erp.servidor.producao.interno;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.producao.ItemFicha;
import com.suxberger.erp.contrato.producao.SalvarPreparacao;
import com.suxberger.erp.servidor.estoque.EstoqueApi;
import com.suxberger.erp.servidor.estoque.InsumoParaFicha;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Cadastro das preparações e das fichas técnicas; custos pelo custo médio atual do estoque. */
@Service
@Transactional
class FichasTecnicas {

    private static final UUID NENHUMA = new UUID(0, 0);

    private final PreparacaoRepository preparacoes;
    private final EstoqueApi estoque;

    FichasTecnicas(PreparacaoRepository preparacoes, EstoqueApi estoque) {
        this.preparacoes = preparacoes;
        this.estoque = estoque;
    }

    @Transactional(readOnly = true)
    List<com.suxberger.erp.contrato.producao.Preparacao> listar() {
        List<Preparacao> todas = preparacoes.findAllByOrderByNomeAsc();
        Map<UUID, InsumoParaFicha> insumos = estoque.insumos(todas.stream()
                .flatMap(p -> p.getItens().stream())
                .map(ItemDaFicha::insumoId)
                .collect(Collectors.toSet()));
        return todas.stream().map(p -> paraDto(p, insumos)).toList();
    }

    com.suxberger.erp.contrato.producao.Preparacao criar(SalvarPreparacao dados) {
        exigirNomeLivre(dados.nome(), NENHUMA);
        Map<UUID, InsumoParaFicha> insumos = exigirInsumos(dados);
        return paraDto(preparacoes.save(new Preparacao(dados)), insumos);
    }

    com.suxberger.erp.contrato.producao.Preparacao alterar(UUID id, SalvarPreparacao dados) {
        Preparacao preparacao = buscar(id);
        exigirNomeLivre(dados.nome(), id);
        Map<UUID, InsumoParaFicha> insumos = exigirInsumos(dados);
        preparacao.alterar(dados);
        return paraDto(preparacao, insumos);
    }

    Preparacao buscar(UUID id) {
        return preparacoes
                .findById(id)
                .orElseThrow(() ->
                        new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Preparação não encontrada."));
    }

    static Map<UUID, BigDecimal> custos(Collection<InsumoParaFicha> insumos) {
        return insumos.stream().collect(Collectors.toMap(InsumoParaFicha::id, InsumoParaFicha::custoMedio));
    }

    private Map<UUID, InsumoParaFicha> exigirInsumos(SalvarPreparacao dados) {
        Map<UUID, InsumoParaFicha> insumos = estoque.insumos(
                dados.itens().stream().map(SalvarPreparacao.Item::insumoId).toList());
        for (SalvarPreparacao.Item item : dados.itens()) {
            InsumoParaFicha insumo = insumos.get(item.insumoId());
            if (insumo == null) {
                throw new ErroNegocioException(CodigoErro.FICHA_TECNICA_INVALIDA, "Insumo da ficha não encontrado.");
            }
            if (!insumo.ativo()) {
                throw new ErroNegocioException(
                        CodigoErro.FICHA_TECNICA_INVALIDA, "O insumo \"" + insumo.nome() + "\" está inativo.");
            }
        }
        return insumos;
    }

    private void exigirNomeLivre(String nome, UUID id) {
        if (preparacoes.existsByNomeIgnoreCaseAndIdNot(nome.strip(), id)) {
            throw new ErroNegocioException(CodigoErro.NOME_EM_USO, "Já existe uma preparação com esse nome.");
        }
    }

    static com.suxberger.erp.contrato.producao.Preparacao paraDto(
            Preparacao preparacao, Map<UUID, InsumoParaFicha> insumos) {
        Map<UUID, BigDecimal> custos = custos(insumos.values());
        List<ItemFicha> itens = preparacao.getItens().stream()
                .map(i -> {
                    InsumoParaFicha insumo = insumos.get(i.insumoId());
                    BigDecimal custoMedio = insumo == null ? BigDecimal.ZERO : insumo.custoMedio();
                    return new ItemFicha(
                            i.insumoId(),
                            insumo == null ? "—" : insumo.nome(),
                            insumo == null ? null : insumo.unidade(),
                            i.quantidade(),
                            custoMedio,
                            i.quantidade().multiply(custoMedio).setScale(2, RoundingMode.HALF_UP));
                })
                .toList();
        return new com.suxberger.erp.contrato.producao.Preparacao(
                preparacao.getId(),
                preparacao.getNome(),
                preparacao.getRendimentoKg(),
                preparacao.isAtiva(),
                itens,
                preparacao.custoReceita(custos),
                preparacao.custoPorKg(custos));
    }
}
