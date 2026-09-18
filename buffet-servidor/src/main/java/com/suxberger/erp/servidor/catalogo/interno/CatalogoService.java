package com.suxberger.erp.servidor.catalogo.interno;

import com.suxberger.erp.contrato.catalogo.SalvarCategoria;
import com.suxberger.erp.contrato.catalogo.SalvarProduto;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.catalogo.CatalogoAlterado;
import com.suxberger.erp.servidor.catalogo.CatalogoApi;
import com.suxberger.erp.servidor.catalogo.ProdutoVigente;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class CatalogoService implements CatalogoApi {

    private static final UUID NENHUM = new UUID(0, 0);

    private final CategoriaRepository categorias;
    private final ProdutoRepository produtos;
    private final ApplicationEventPublisher eventos;

    CatalogoService(CategoriaRepository categorias, ProdutoRepository produtos, ApplicationEventPublisher eventos) {
        this.categorias = categorias;
        this.produtos = produtos;
        this.eventos = eventos;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProdutoVigente> produto(UUID id) {
        return produtos.findById(id).map(Produto::vigente);
    }

    @Transactional(readOnly = true)
    List<com.suxberger.erp.contrato.catalogo.Categoria> categorias() {
        return categorias.findAllByOrderByOrdemAscNomeAsc().stream()
                .map(Categoria::paraDto)
                .toList();
    }

    com.suxberger.erp.contrato.catalogo.Categoria criarCategoria(SalvarCategoria dados) {
        exigirNomeDeCategoriaLivre(dados.nome(), NENHUM);
        Categoria categoria = categorias.save(new Categoria(dados.nome(), dados.ordem()));
        alterado();
        return categoria.paraDto();
    }

    com.suxberger.erp.contrato.catalogo.Categoria alterarCategoria(UUID id, SalvarCategoria dados) {
        Categoria categoria = categorias.findById(id).orElseThrow(() -> naoEncontrado("Categoria"));
        exigirNomeDeCategoriaLivre(dados.nome(), id);
        categoria.alterar(dados.nome(), dados.ordem());
        alterado();
        return categoria.paraDto();
    }

    @Transactional(readOnly = true)
    List<com.suxberger.erp.contrato.catalogo.Produto> produtos(boolean soAtivos) {
        return (soAtivos ? produtos.findAllByAtivoTrueOrderByNomeAsc() : produtos.findAllByOrderByNomeAsc())
                .stream().map(Produto::paraDto).toList();
    }

    com.suxberger.erp.contrato.catalogo.Produto criarProduto(SalvarProduto dados) {
        validar(dados, NENHUM);
        Produto produto = produtos.save(new Produto(dados));
        alterado();
        return produto.paraDto();
    }

    com.suxberger.erp.contrato.catalogo.Produto alterarProduto(UUID id, SalvarProduto dados) {
        Produto produto = produtos.findById(id).orElseThrow(() -> naoEncontrado("Produto"));
        validar(dados, id);
        produto.alterar(dados);
        alterado();
        return produto.paraDto();
    }

    private void validar(SalvarProduto dados, UUID id) {
        if (!categorias.existsById(dados.categoriaId())) {
            throw new ErroNegocioException(CodigoErro.REQUISICAO_INVALIDA, "Categoria inexistente.");
        }
        if (dados.codigoBarras() != null
                && !dados.codigoBarras().isBlank()
                && produtos.existsByCodigoBarrasAndIdNot(dados.codigoBarras().strip(), id)) {
            throw new ErroNegocioException(CodigoErro.NOME_EM_USO, "Código de barras já usado por outro produto.");
        }
    }

    private void exigirNomeDeCategoriaLivre(String nome, UUID id) {
        if (categorias.existsByNomeIgnoreCaseAndIdNot(nome.strip(), id)) {
            throw new ErroNegocioException(CodigoErro.NOME_EM_USO, "Já existe uma categoria com esse nome.");
        }
    }

    private void alterado() {
        eventos.publishEvent(new CatalogoAlterado());
    }

    private static ErroNegocioException naoEncontrado(String o) {
        return new ErroNegocioException(CodigoErro.RECURSO_NAO_ENCONTRADO, o + " não encontrado(a).");
    }
}
