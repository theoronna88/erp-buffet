package com.suxberger.erp.terminal.telas.relatorios;

import com.suxberger.erp.contrato.relatorios.RelatorioDeProducao;
import com.suxberger.erp.contrato.relatorios.RelatorioDeVendas;
import com.suxberger.erp.terminal.impressao.PdfSimples;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.function.Supplier;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/** Relatório de vendas por período (seção 11.4 do plano): consulta, exporta em CSV e imprime na A4. */
public class RelatoriosViewModel {

    /** Impressora A4 deste terminal (lança se não houver). */
    public interface ImpressaoA4 {
        void imprimir(String nome, byte[] pdf);
    }

    private final ServicoDeRelatorios servico;
    private final Tarefas tarefas;
    private final TratamentoDeErros erros;
    private final ImpressaoA4 a4;
    private final Supplier<String> nomeDoTerminal;
    private final Clock relogio;

    private final ObjectProperty<LocalDate> de = new SimpleObjectProperty<>();
    private final ObjectProperty<LocalDate> ate = new SimpleObjectProperty<>();
    private final ObjectProperty<RelatorioDeVendas> relatorio = new SimpleObjectProperty<>();
    private final ObjectProperty<RelatorioDeProducao> producao = new SimpleObjectProperty<>();
    private final StringProperty mensagem = new SimpleStringProperty("");

    public RelatoriosViewModel(
            ServicoDeRelatorios servico,
            Tarefas tarefas,
            TratamentoDeErros erros,
            ImpressaoA4 a4,
            Supplier<String> nomeDoTerminal,
            Clock relogio) {
        this.servico = servico;
        this.tarefas = tarefas;
        this.erros = erros;
        this.a4 = a4;
        this.nomeDoTerminal = nomeDoTerminal;
        this.relogio = relogio;
        LocalDate hoje = LocalDate.now(relogio);
        de.set(hoje);
        ate.set(hoje);
    }

    public void hoje() {
        LocalDate hoje = LocalDate.now(relogio);
        de.set(hoje);
        ate.set(hoje);
        gerar();
    }

    public void gerar() {
        LocalDate inicio = de.get();
        LocalDate fim = ate.get();
        if (inicio == null || fim == null) {
            mensagem.set("Escolha as datas inicial e final.");
            return;
        }
        if (fim.isBefore(inicio)) {
            mensagem.set("A data final é anterior à inicial.");
            return;
        }
        mensagem.set("Gerando…");
        tarefas.executar(
                () -> new Gerado(servico.vendas(inicio, fim), servico.producao(inicio, fim)),
                gerado -> {
                    producao.set(gerado.producao());
                    relatorio.set(gerado.vendas());
                    mensagem.set(gerado.vendas().resumo().comandas() == 0 ? "Nenhuma venda no período." : "");
                },
                this::falhou);
    }

    /** Nome sugerido para o arquivo CSV. */
    public String nomeDoArquivo() {
        DateTimeFormatter f = DateTimeFormatter.BASIC_ISO_DATE;
        RelatorioDeVendas atual = relatorio.get();
        return atual == null
                ? "vendas.csv"
                : "vendas-" + f.format(atual.de())
                        + (atual.de().equals(atual.ate()) ? "" : "-a-" + f.format(atual.ate())) + ".csv";
    }

    public void exportarCsv(Path arquivo) {
        RelatorioDeVendas atual = relatorio.get();
        if (atual == null) {
            mensagem.set("Gere o relatório antes de exportar.");
            return;
        }
        tarefas.executar(
                () -> {
                    try {
                        Files.writeString(
                                arquivo, ExportacaoDeRelatorio.csv(atual, producao.get()), StandardCharsets.UTF_8);
                        return arquivo;
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                },
                salvo -> mensagem.set("Exportado para " + salvo + "."),
                erro -> mensagem.set("Não foi possível salvar o arquivo: " + erro.getMessage()));
    }

    public void imprimirA4() {
        RelatorioDeVendas atual = relatorio.get();
        if (atual == null) {
            mensagem.set("Gere o relatório antes de imprimir.");
            return;
        }
        tarefas.executar(
                () -> {
                    a4.imprimir(
                            "Relatório de vendas",
                            PdfSimples.documento(ExportacaoDeRelatorio.linhasA4(
                                    atual, producao.get(), nomeDoTerminal.get(), relogio.instant())));
                    return atual;
                },
                impresso -> mensagem.set("Relatório enviado para a impressora A4."),
                erro -> mensagem.set("Falha na impressora A4: " + erro.getMessage()));
    }

    private void falhou(Throwable erro) {
        erros.tratar(erro).ifPresent(mensagem::set);
    }

    public ObjectProperty<LocalDate> deProperty() {
        return de;
    }

    public ObjectProperty<LocalDate> ateProperty() {
        return ate;
    }

    public ObjectProperty<RelatorioDeVendas> relatorioProperty() {
        return relatorio;
    }

    public ObjectProperty<RelatorioDeProducao> producaoProperty() {
        return producao;
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }

    private record Gerado(RelatorioDeVendas vendas, RelatorioDeProducao producao) {}
}
