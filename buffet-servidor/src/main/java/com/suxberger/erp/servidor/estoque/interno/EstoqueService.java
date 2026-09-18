package com.suxberger.erp.servidor.estoque.interno;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.estoque.MovimentoEstoque;
import com.suxberger.erp.contrato.estoque.RegistrarEntrada;
import com.suxberger.erp.contrato.estoque.RegistrarInventario;
import com.suxberger.erp.contrato.estoque.SalvarInsumo;
import com.suxberger.erp.contrato.estoque.TipoMovimentoEstoque;
import com.suxberger.erp.servidor.acesso.AcessoApi;
import com.suxberger.erp.servidor.acesso.NomesDeAcesso;
import com.suxberger.erp.servidor.estoque.EstoqueApi;
import com.suxberger.erp.servidor.estoque.InsumoParaFicha;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class EstoqueService implements EstoqueApi {

    private static final UUID NENHUM = new UUID(0, 0);

    private final InsumoRepository insumos;
    private final ExtratoDeEstoque movimentos;
    private final AcessoApi acesso;
    private final NomesDeAcesso nomes;
    private final Clock relogio;

    EstoqueService(
            InsumoRepository insumos,
            ExtratoDeEstoque movimentos,
            AcessoApi acesso,
            NomesDeAcesso nomes,
            Clock relogio) {
        this.insumos = insumos;
        this.movimentos = movimentos;
        this.acesso = acesso;
        this.nomes = nomes;
        this.relogio = relogio;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, InsumoParaFicha> insumos(Collection<UUID> ids) {
        return insumos.findAllById(ids).stream()
                .map(Insumo::paraFicha)
                .collect(Collectors.toMap(InsumoParaFicha::id, Function.identity()));
    }

    @Override
    public BigDecimal baixarParaProducao(UUID referencia, Map<UUID, BigDecimal> consumo, String descricao) {
        List<Insumo> bloqueados = insumos.paraMovimentar(consumo.keySet());
        List<ExtratoDeEstoque.DaReferencia> feitas = movimentos.daReferencia(referencia);
        if (!feitas.isEmpty()) {
            return feitas.stream()
                    .filter(m -> m.tipo() == TipoMovimentoEstoque.PRODUCAO)
                    .map(m -> m.valor().negate())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }
        if (bloqueados.size() != consumo.size()) {
            throw new ErroNegocioException(CodigoErro.INSUMO_INVALIDO, "Insumo da ficha técnica não encontrado.");
        }
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        UUID operador = acesso.operadorAtual().orElse(null);
        for (Insumo insumo : bloqueados) {
            BigDecimal quantidade = consumo.get(insumo.getId());
            BigDecimal valor = insumo.baixar(quantidade);
            total = total.add(valor);
            movimentos.registrar(
                    insumo,
                    TipoMovimentoEstoque.PRODUCAO,
                    quantidade.negate(),
                    valor.negate(),
                    descricao,
                    referencia,
                    operador,
                    relogio.instant());
        }
        return total;
    }

    @Override
    public void estornarProducao(UUID referencia, String descricao) {
        List<ExtratoDeEstoque.DaReferencia> feitas = movimentos.daReferencia(referencia);
        if (feitas.stream().anyMatch(m -> m.tipo() == TipoMovimentoEstoque.ESTORNO_PRODUCAO)) {
            return;
        }
        List<ExtratoDeEstoque.DaReferencia> baixas = feitas.stream()
                .filter(m -> m.tipo() == TipoMovimentoEstoque.PRODUCAO)
                .toList();
        if (baixas.isEmpty()) {
            return;
        }
        Map<UUID, Insumo> bloqueados =
                insumos
                        .paraMovimentar(baixas.stream()
                                .map(ExtratoDeEstoque.DaReferencia::insumo)
                                .toList())
                        .stream()
                        .collect(Collectors.toMap(Insumo::getId, Function.identity()));
        UUID operador = acesso.operadorAtual().orElse(null);
        for (ExtratoDeEstoque.DaReferencia baixa : baixas) {
            Insumo insumo = bloqueados.get(baixa.insumo());
            // Devolve pelo valor da baixa (não pelo custo de hoje): o custo médio volta ao que seria sem ela.
            insumo.entrada(baixa.quantidade().negate(), baixa.valor().negate());
            movimentos.registrar(
                    insumo,
                    TipoMovimentoEstoque.ESTORNO_PRODUCAO,
                    baixa.quantidade().negate(),
                    baixa.valor().negate(),
                    descricao,
                    referencia,
                    operador,
                    relogio.instant());
        }
    }

    @Transactional(readOnly = true)
    List<com.suxberger.erp.contrato.estoque.Insumo> listar() {
        return insumos.findAllByOrderByNomeAsc().stream().map(Insumo::paraDto).toList();
    }

    com.suxberger.erp.contrato.estoque.Insumo criar(SalvarInsumo dados) {
        exigirNomeLivre(dados.nome(), NENHUM);
        return insumos.save(new Insumo(dados)).paraDto();
    }

    com.suxberger.erp.contrato.estoque.Insumo alterar(UUID id, SalvarInsumo dados) {
        Insumo insumo = buscar(id);
        exigirNomeLivre(dados.nome(), id);
        if (insumo.getUnidade() != dados.unidade() && movimentos.existem(id)) {
            throw new ErroNegocioException(
                    CodigoErro.INSUMO_INVALIDO,
                    "Não é possível mudar a unidade de um insumo que já tem movimentos: cadastre outro insumo.");
        }
        insumo.alterar(dados);
        return insumo.paraDto();
    }

    com.suxberger.erp.contrato.estoque.Insumo entrada(RegistrarEntrada entrada) {
        Insumo insumo = paraMovimentar(entrada.insumoId());
        BigDecimal valor = insumo.entrada(entrada.quantidade(), entrada.valorTotal());
        movimentos.registrar(
                insumo,
                TipoMovimentoEstoque.ENTRADA,
                entrada.quantidade(),
                valor,
                descricaoDaEntrada(entrada),
                null,
                acesso.operadorAtual().orElse(null),
                relogio.instant());
        return insumo.paraDto();
    }

    com.suxberger.erp.contrato.estoque.Insumo inventario(RegistrarInventario contagem) {
        Insumo insumo = paraMovimentar(contagem.insumoId());
        BigDecimal diferenca = insumo.ajustar(contagem.contado());
        if (diferenca.signum() != 0) {
            String observacao =
                    contagem.observacao() == null || contagem.observacao().isBlank()
                            ? ""
                            : ": " + contagem.observacao().strip();
            movimentos.registrar(
                    insumo,
                    TipoMovimentoEstoque.AJUSTE,
                    diferenca,
                    insumo.valorDe(diferenca),
                    "Inventário" + observacao,
                    null,
                    acesso.operadorAtual().orElse(null),
                    relogio.instant());
        }
        return insumo.paraDto();
    }

    @Transactional(readOnly = true)
    List<MovimentoEstoque> extrato(UUID insumo, int limite) {
        buscar(insumo);
        return movimentos.recentes(insumo, Math.clamp(limite, 1, 500)).stream()
                .map(m -> new MovimentoEstoque(
                        m.id(),
                        m.tipo(),
                        m.quantidade(),
                        m.valor(),
                        m.saldoApos(),
                        m.custoMedioApos(),
                        m.descricao(),
                        m.operadorId() == null ? "—" : nomes.operador(m.operadorId()),
                        m.registradoEm()))
                .toList();
    }

    private Insumo paraMovimentar(UUID id) {
        return insumos.paraMovimentar(id)
                .orElseThrow(
                        () -> new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Insumo não encontrado."));
    }

    private Insumo buscar(UUID id) {
        return insumos.findById(id)
                .orElseThrow(
                        () -> new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, "Insumo não encontrado."));
    }

    private void exigirNomeLivre(String nome, UUID id) {
        if (insumos.existsByNomeIgnoreCaseAndIdNot(nome.strip(), id)) {
            throw new ErroNegocioException(CodigoErro.NOME_EM_USO, "Já existe um insumo com esse nome.");
        }
    }

    private static String descricaoDaEntrada(RegistrarEntrada entrada) {
        StringBuilder descricao = new StringBuilder("Entrada");
        if (entrada.fornecedor() != null && !entrada.fornecedor().isBlank()) {
            descricao.append(" — ").append(entrada.fornecedor().strip());
        }
        if (entrada.documento() != null && !entrada.documento().isBlank()) {
            descricao.append(" (doc. ").append(entrada.documento().strip()).append(')');
        }
        return descricao.toString();
    }
}
