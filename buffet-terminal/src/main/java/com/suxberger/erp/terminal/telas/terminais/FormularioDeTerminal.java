package com.suxberger.erp.terminal.telas.terminais;

import com.suxberger.erp.contrato.acesso.AlterarTerminal;
import com.suxberger.erp.contrato.acesso.TelaInicial;
import com.suxberger.erp.contrato.acesso.Terminal;
import com.suxberger.erp.contrato.hardware.ConfiguracaoBalanca;
import com.suxberger.erp.contrato.hardware.ConfiguracaoGaveta;
import com.suxberger.erp.contrato.hardware.ConfiguracaoHardware;
import com.suxberger.erp.contrato.hardware.ConfiguracaoImpressao;
import com.suxberger.erp.contrato.hardware.ConfiguracaoTela;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.TipoBalanca;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/**
 * Campos do formulário de configuração de um terminal (nome, tela inicial, balança, impressoras por finalidade,
 * gaveta, tela), com conversão de e para o contrato. Impressora {@code null}: nenhuma.
 */
public class FormularioDeTerminal {

    public final StringProperty nome = new SimpleStringProperty();
    public final ObjectProperty<TelaInicial> telaInicial = new SimpleObjectProperty<>();
    public final ObjectProperty<TipoBalanca> tipoBalanca = new SimpleObjectProperty<>();
    public final StringProperty portaBalanca = new SimpleStringProperty();
    public final StringProperty baud = new SimpleStringProperty();
    public final StringProperty pesoMinimo = new SimpleStringProperty();
    public final StringProperty leiturasEstaveis = new SimpleStringProperty();
    public final BooleanProperty lancamentoAutomatico = new SimpleBooleanProperty();
    public final StringProperty pesosSimulados = new SimpleStringProperty();
    public final ObjectProperty<Impressora> comprovante = new SimpleObjectProperty<>();
    public final ObjectProperty<Impressora> ticketPesagem = new SimpleObjectProperty<>();
    public final ObjectProperty<Impressora> documentoA4 = new SimpleObjectProperty<>();
    public final ObjectProperty<Impressora> gaveta = new SimpleObjectProperty<>();
    public final BooleanProperty telaCheia = new SimpleBooleanProperty();
    public final StringProperty bloqueioSegundos = new SimpleStringProperty();

    private ConfiguracaoBalanca balancaOriginal;

    /** Preenche com a configuração atual do terminal, resolvendo as impressoras pela lista disponível. */
    public void carregar(Terminal terminal, List<Impressora> disponiveis) {
        ConfiguracaoHardware c = terminal.configuracao();
        balancaOriginal = c.balanca();
        nome.set(terminal.nome());
        telaInicial.set(terminal.telaInicial());
        tipoBalanca.set(c.balanca().tipo());
        portaBalanca.set(c.balanca().porta());
        baud.set(String.valueOf(c.balanca().baud()));
        pesoMinimo.set(String.valueOf(c.balanca().pesoMinimoGramas()));
        leiturasEstaveis.set(String.valueOf(c.balanca().leiturasEstaveis()));
        lancamentoAutomatico.set(c.balanca().lancamentoAutomatico());
        pesosSimulados.set(String.join(
                ", ",
                c.balanca().pesosSimuladosGramas().stream().map(String::valueOf).toList()));
        comprovante.set(achar(disponiveis, c.impressao().comprovante()));
        ticketPesagem.set(achar(disponiveis, c.impressao().ticketPesagem()));
        documentoA4.set(achar(disponiveis, c.impressao().documentoA4()));
        gaveta.set(achar(disponiveis, c.gaveta().impressoraId()));
        telaCheia.set(c.tela().telaCheia());
        bloqueioSegundos.set(String.valueOf(c.tela().bloqueioInatividadeSegundos()));
    }

    /** @throws IllegalArgumentException com a mensagem ao operador, se algum número for inválido */
    public AlterarTerminal paraAlteracao() {
        ConfiguracaoBalanca balanca = new ConfiguracaoBalanca(
                tipoBalanca.get(),
                vazioParaNulo(portaBalanca.get()),
                inteiro(baud.get(), "velocidade da balança"),
                inteiro(pesoMinimo.get(), "peso mínimo"),
                inteiro(leiturasEstaveis.get(), "leituras estáveis"),
                lancamentoAutomatico.get(),
                pesos(pesosSimulados.get()),
                balancaOriginal == null ? null : balancaOriginal.semente(),
                balancaOriginal == null ? 200 : balancaOriginal.intervaloLeituraMs(),
                balancaOriginal == null ? 0 : balancaOriginal.chanceErro());
        return new AlterarTerminal(
                nome.get() == null ? "" : nome.get().strip(),
                telaInicial.get(),
                new ConfiguracaoHardware(
                        balanca,
                        new ConfiguracaoImpressao(
                                id(comprovante.get()), id(ticketPesagem.get()), id(documentoA4.get())),
                        new ConfiguracaoGaveta(id(gaveta.get())),
                        new ConfiguracaoTela(
                                telaCheia.get(), inteiro(bloqueioSegundos.get(), "bloqueio por inatividade"))));
    }

    static List<Integer> pesos(String texto) {
        if (texto == null || texto.isBlank()) {
            return List.of();
        }
        return Arrays.stream(texto.split("[,;\\s]+"))
                .filter(p -> !p.isBlank())
                .map(p -> inteiro(p, "pesos simulados"))
                .toList();
    }

    private static int inteiro(String texto, String campo) {
        try {
            return Integer.parseInt(texto == null ? "" : texto.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Número inválido em " + campo + ".");
        }
    }

    private static String vazioParaNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }

    private static UUID id(Impressora impressora) {
        return impressora == null ? null : impressora.id();
    }

    private static Impressora achar(List<Impressora> disponiveis, UUID id) {
        return id == null
                ? null
                : disponiveis.stream()
                        .filter(i -> i.id().equals(id))
                        .findFirst()
                        .orElse(null);
    }
}
