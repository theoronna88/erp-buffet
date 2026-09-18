package com.suxberger.erp.servidor.plataforma.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.suxberger.erp.contrato.erro.CampoInvalido;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

class TratamentoDeErrosTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ControllerDeTeste())
            .setControllerAdvice(new TratamentoDeErros())
            .build();

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void erroDeNegocioUsaCodigoEStatusDoCodigo() throws Exception {
        ProblemaApi problema = chamar(get("/negocio"));

        assertThat(problema.status()).isEqualTo(422);
        assertThat(problema.codigo()).isEqualTo("REGRA_DE_NEGOCIO");
        assertThat(problema.detail()).isEqualTo("Comanda já fechada.");
    }

    @Test
    void validacaoListaOsCamposInvalidos() throws Exception {
        ProblemaApi problema = chamar(post("/validacao")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\": \"\", \"quantidade\": 0}"));

        assertThat(problema.status()).isEqualTo(400);
        assertThat(problema.codigo()).isEqualTo("REQUISICAO_INVALIDA");
        assertThat(problema.campos()).extracting(CampoInvalido::campo).containsExactlyInAnyOrder("nome", "quantidade");
    }

    @Test
    void jsonMalformadoViraRequisicaoInvalida() throws Exception {
        ProblemaApi problema = chamar(
                post("/validacao").contentType(MediaType.APPLICATION_JSON).content("{nao é json"));

        assertThat(problema.status()).isEqualTo(400);
        assertThat(problema.codigo()).isEqualTo("REQUISICAO_INVALIDA");
    }

    @Test
    void conflitoDeVersaoViraRegistroAlterado() throws Exception {
        ProblemaApi problema = chamar(get("/concorrencia"));

        assertThat(problema.status()).isEqualTo(409);
        assertThat(problema.codigo()).isEqualTo(CodigoErro.REGISTRO_ALTERADO.name());
    }

    @Test
    void erroDoFrameworkRecebeCodigoGenerico() throws Exception {
        ProblemaApi problema = chamar(delete("/negocio"));

        assertThat(problema.status()).isEqualTo(405);
        assertThat(problema.codigo()).isEqualTo("METODO_NAO_SUPORTADO");
    }

    @Test
    void erroInesperadoNaoExpoeDetalhesInternos() throws Exception {
        ProblemaApi problema = chamar(get("/inesperado"));

        assertThat(problema.status()).isEqualTo(500);
        assertThat(problema.codigo()).isEqualTo("ERRO_INTERNO");
        assertThat(problema.detail()).doesNotContain("segredo");
    }

    private ProblemaApi chamar(RequestBuilder requisicao) throws Exception {
        MvcResult resultado = mvc.perform(requisicao).andReturn();
        assertThat(resultado.getResponse().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        return json.readValue(resultado.getResponse().getContentAsString(), ProblemaApi.class);
    }

    @RestController
    static class ControllerDeTeste {

        record Pedido(@NotBlank String nome, @Positive int quantidade) {}

        @GetMapping("/negocio")
        void negocio() {
            throw new ErroNegocioException(CodigoErro.REGRA_DE_NEGOCIO, "Comanda já fechada.");
        }

        @PostMapping("/validacao")
        void validacao(@Valid @RequestBody Pedido pedido) {}

        @GetMapping("/concorrencia")
        void concorrencia() {
            throw new OptimisticLockingFailureException("versão antiga");
        }

        @GetMapping("/inesperado")
        void inesperado() {
            throw new IllegalStateException("segredo interno");
        }
    }
}
