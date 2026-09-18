package com.suxberger.erp.servidor.acesso;

import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.CAIXA;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.GERENTE;
import static com.suxberger.erp.servidor.suporte.AcessosDeTeste.SUPORTE;
import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.erro.ProblemaApi;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste;
import com.suxberger.erp.servidor.suporte.AcessosDeTeste.OperadorDeTeste;
import com.suxberger.erp.servidor.suporte.ClienteHttp;
import com.suxberger.erp.servidor.suporte.DadosDeTeste;
import com.suxberger.erp.servidor.suporte.TerminalDeTeste;
import com.suxberger.erp.servidor.suporte.TesteDeIntegracao;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.json.JsonMapper;

/** Ninguém concede o que não tem: o gerente não vira técnico nem mexe no técnico. */
@TesteDeIntegracao
class DelegacaoIT {

    @LocalServerPort
    private int porta;

    @Autowired
    private AcessosDeTeste acessos;

    private final JsonMapper json = JsonMapper.builder().build();
    private ClienteHttp cliente;
    private OperadorDeTeste gerente;
    private TerminalDeTeste terminalDoGerente;

    @BeforeEach
    void preparar() {
        cliente = new ClienteHttp(porta);
        gerente = acessos.novoOperador(GERENTE);
        terminalDoGerente = acessos.logado(gerente);
    }

    @Test
    void gerenteNaoAtribuiOPapelSuporte() {
        HttpResponse<String> aSiMesmo = cliente.put(
                "/api/v1/operadores/" + gerente.id(),
                operador(gerente.nome(), null, true, GERENTE, SUPORTE),
                terminalDoGerente.cabecalhos());
        HttpResponse<String> aOutro = cliente.post(
                "/api/v1/operadores",
                operador("Novo técnico", DadosDeTeste.pinUnico(), true, SUPORTE),
                terminalDoGerente.cabecalhos());

        assertThat(codigo(aSiMesmo)).isEqualTo("SEM_PERMISSAO");
        assertThat(codigo(aOutro)).isEqualTo("SEM_PERMISSAO");
    }

    @Test
    void gerenteNaoCriaNemAmpliaPapelComPermissaoDoTecnico() {
        HttpResponse<String> criar = cliente.post(
                "/api/v1/papeis", papel("Quase técnico", "CONFIGURAR_TERMINAIS"), terminalDoGerente.cabecalhos());
        HttpResponse<String> ampliarGerente = cliente.put(
                "/api/v1/papeis/" + GERENTE, papel("Gerente", "CONFIGURAR_TERMINAIS"), terminalDoGerente.cabecalhos());
        HttpResponse<String> mexerNoSuporte = cliente.put(
                "/api/v1/papeis/" + SUPORTE, papel("Suporte", "VER_RELATORIOS"), terminalDoGerente.cabecalhos());

        assertThat(codigo(criar)).isEqualTo("SEM_PERMISSAO");
        assertThat(codigo(ampliarGerente)).isEqualTo("SEM_PERMISSAO");
        assertThat(codigo(mexerNoSuporte)).isEqualTo("SEM_PERMISSAO");
    }

    @Test
    void gerenteNaoTrocaOPinDoTecnico() {
        OperadorDeTeste tecnico = acessos.novoOperador(SUPORTE);

        HttpResponse<String> resposta = cliente.put(
                "/api/v1/operadores/" + tecnico.id(),
                operador(tecnico.nome(), DadosDeTeste.pinUnico(), true, SUPORTE),
                terminalDoGerente.cabecalhos());

        assertThat(codigo(resposta)).isEqualTo("SEM_PERMISSAO");
    }

    @Test
    void gerenteCadastraCaixaECriaPapelDentroDoQueTem() {
        HttpResponse<String> caixa = cliente.post(
                "/api/v1/operadores",
                operador("Novo caixa", DadosDeTeste.pinUnico(), true, CAIXA),
                terminalDoGerente.cabecalhos());
        HttpResponse<String> papel = cliente.post(
                "/api/v1/papeis",
                papel(DadosDeTeste.nomeUnico("Caixa sênior"), "OPERAR_CAIXA", "DAR_DESCONTO"),
                terminalDoGerente.cabecalhos());

        assertThat(caixa.statusCode()).isEqualTo(201);
        assertThat(papel.statusCode()).isEqualTo(201);
    }

    @Test
    void ninguemDesativaASiMesmo() {
        HttpResponse<String> resposta = cliente.put(
                "/api/v1/operadores/" + gerente.id(),
                operador(gerente.nome(), null, false, GERENTE),
                terminalDoGerente.cabecalhos());

        assertThat(codigo(resposta)).isEqualTo("REQUISICAO_INVALIDA");
    }

    @Test
    void tecnicoComTudoAtribuiSuporte() {
        TerminalDeTeste tecnico = acessos.logado(acessos.novoOperador(GERENTE, SUPORTE));

        HttpResponse<String> resposta = cliente.post(
                "/api/v1/operadores",
                operador("Outro técnico", DadosDeTeste.pinUnico(), true, SUPORTE),
                tecnico.cabecalhos());

        assertThat(resposta.statusCode()).isEqualTo(201);
    }

    private String operador(String nome, String pin, boolean ativo, UUID... papeis) {
        return json.writeValueAsString(new java.util.LinkedHashMap<String, Object>() {
            {
                put("nome", nome);
                put("pin", pin);
                put("ativo", ativo);
                put("papeis", java.util.List.of(papeis));
            }
        });
    }

    private String papel(String nome, String... permissoes) {
        return json.writeValueAsString(java.util.Map.of("nome", nome, "permissoes", java.util.List.of(permissoes)));
    }

    private String codigo(HttpResponse<String> resposta) {
        return json.readValue(resposta.body(), ProblemaApi.class).codigo();
    }
}
