package com.suxberger.erp.terminal.telas.relatorios;

import com.suxberger.erp.contrato.relatorios.RelatorioDeVendas;
import com.suxberger.erp.terminal.impressao.Layouts;
import com.suxberger.erp.terminal.ui.Formatos;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Relatório de vendas em CSV (para planilha: separador ";", vírgula decimal, UTF-8 com BOM, como o Excel em
 * português espera) e em linhas de texto para o PDF A4.
 */
public final class ExportacaoDeRelatorio {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String BOM = "﻿";

    private ExportacaoDeRelatorio() {}

    public static String csv(RelatorioDeVendas r) {
        List<String> linhas = new ArrayList<>();
        linhas.add(linha("Relatório de vendas", DATA.format(r.de()) + " a " + DATA.format(r.ate())));
        linhas.add("");
        RelatorioDeVendas.Resumo s = r.resumo();
        linhas.add(linha("Resumo", "Valor"));
        linhas.add(linha("Comandas fechadas", String.valueOf(s.comandas())));
        linhas.add(linha("Total vendido", valor(s.total())));
        linhas.add(linha("Ticket médio", valor(s.ticketMedio())));
        linhas.add(linha("Peso vendido (kg)", kg(s.pesoGramas())));
        linhas.add(linha("Descontos", valor(s.descontos())));
        linhas.add(linha("Itens cancelados", String.valueOf(s.itensCancelados())));
        linhas.add(linha("Valor cancelado", valor(s.valorCancelado())));
        linhas.add("");
        linhas.add(linha("Hora", "Comandas", "Total"));
        r.porHora().forEach(h -> linhas.add(linha(hora(h.hora()), String.valueOf(h.comandas()), valor(h.total()))));
        linhas.add("");
        linhas.add(linha("Forma de pagamento", "Comandas", "Valor"));
        r.porForma()
                .forEach(f -> linhas.add(
                        linha(Layouts.nomeDaForma(f.forma()), String.valueOf(f.comandas()), valor(f.valor()))));
        linhas.add("");
        linhas.add(linha("Operador", "Comandas", "Total"));
        r.porOperador().forEach(o -> linhas.add(linha(o.operador(), String.valueOf(o.comandas()), valor(o.total()))));
        linhas.add("");
        linhas.add(linha("Item cancelado em", "Comanda", "Item", "Valor", "Motivo", "Operador", "Autorizado por"));
        r.itensCancelados()
                .forEach(i -> linhas.add(linha(
                        Formatos.dataHora(i.em()),
                        String.valueOf(i.comanda()),
                        i.descricao(),
                        valor(i.valor()),
                        i.motivo(),
                        i.operador(),
                        i.autorizador())));
        linhas.add("");
        linhas.add(linha("Comanda cancelada em", "Comanda", "Total", "Motivo", "Operador", "Autorizado por"));
        r.comandasCanceladas()
                .forEach(c -> linhas.add(linha(
                        Formatos.dataHora(c.em()),
                        String.valueOf(c.comanda()),
                        valor(c.total()),
                        c.motivo(),
                        c.operador(),
                        c.autorizador())));
        linhas.add("");
        linhas.add(linha("Desconto em", "Comanda", "Valor", "Motivo", "Operador", "Autorizado por"));
        r.descontos()
                .forEach(d -> linhas.add(linha(
                        Formatos.dataHora(d.em()),
                        String.valueOf(d.comanda()),
                        valor(d.valor()),
                        d.motivo(),
                        d.operador(),
                        d.autorizador())));
        return BOM + String.join("\r\n", linhas) + "\r\n";
    }

    /** Texto do relatório para a A4 (fonte monoespaçada, até 90 colunas). */
    public static List<String> linhasA4(RelatorioDeVendas r, String terminal, Instant geradoEm) {
        List<String> l = new ArrayList<>();
        l.add("RELATÓRIO DE VENDAS — " + DATA.format(r.de()) + " a " + DATA.format(r.ate()));
        l.add("Gerado em " + Formatos.dataHora(geradoEm) + " no terminal " + terminal);
        l.add(Layouts.NAO_FISCAL);
        l.add("");
        RelatorioDeVendas.Resumo s = r.resumo();
        l.add(col("Comandas fechadas", String.valueOf(s.comandas())));
        l.add(col("Total vendido", Formatos.dinheiro(s.total())));
        l.add(col("Ticket médio", Formatos.dinheiro(s.ticketMedio())));
        l.add(col("Peso vendido", kg(s.pesoGramas()) + " kg"));
        l.add(col("Descontos", Formatos.dinheiro(s.descontos())));
        l.add(col("Itens cancelados", s.itensCancelados() + " (" + Formatos.dinheiro(s.valorCancelado()) + ")"));
        l.add("");
        l.add("POR FORMA DE PAGAMENTO");
        r.porForma()
                .forEach(f -> l.add(
                        col(Layouts.nomeDaForma(f.forma()) + " (" + f.comandas() + ")", Formatos.dinheiro(f.valor()))));
        l.add("");
        l.add("POR OPERADOR");
        r.porOperador()
                .forEach(o -> l.add(col(o.operador() + " (" + o.comandas() + ")", Formatos.dinheiro(o.total()))));
        l.add("");
        l.add("POR HORA");
        r.porHora().forEach(h -> l.add(col(hora(h.hora()) + " (" + h.comandas() + ")", Formatos.dinheiro(h.total()))));
        if (!r.itensCancelados().isEmpty()) {
            l.add("");
            l.add("ITENS CANCELADOS");
            r.itensCancelados().forEach(i -> {
                l.add(col(
                        Formatos.dataHora(i.em()) + "  Comanda " + i.comanda() + "  " + i.descricao(),
                        Formatos.dinheiro(i.valor())));
                l.add("    " + i.motivo() + " — " + i.operador() + ", autorizado por " + i.autorizador());
            });
        }
        if (!r.comandasCanceladas().isEmpty()) {
            l.add("");
            l.add("COMANDAS CANCELADAS");
            r.comandasCanceladas().forEach(c -> {
                l.add(col(Formatos.dataHora(c.em()) + "  Comanda " + c.comanda(), Formatos.dinheiro(c.total())));
                l.add("    " + c.motivo() + " — " + c.operador() + ", autorizado por " + c.autorizador());
            });
        }
        if (!r.descontos().isEmpty()) {
            l.add("");
            l.add("DESCONTOS");
            r.descontos().forEach(d -> {
                l.add(col(Formatos.dataHora(d.em()) + "  Comanda " + d.comanda(), Formatos.dinheiro(d.valor())));
                l.add("    " + d.motivo() + " — " + d.operador() + ", autorizado por " + d.autorizador());
            });
        }
        return l;
    }

    private static String col(String esquerda, String direita) {
        int largura = 90;
        String e = esquerda.length() > largura - direita.length() - 1
                ? esquerda.substring(0, largura - direita.length() - 2) + "…"
                : esquerda;
        return e + " ".repeat(Math.max(1, largura - e.length() - direita.length())) + direita;
    }

    private static String linha(String... campos) {
        List<String> escapados = new ArrayList<>();
        for (String campo : campos) {
            String c = campo == null ? "" : campo;
            escapados.add(
                    c.contains(";") || c.contains("\"") || c.contains("\n")
                            ? "\"" + c.replace("\"", "\"\"") + "\""
                            : c);
        }
        return String.join(";", escapados);
    }

    private static String valor(BigDecimal valor) {
        return Formatos.valorEditavel(valor);
    }

    private static String kg(long gramas) {
        return String.format(Locale.of("pt", "BR"), "%.3f", gramas / 1000.0);
    }

    private static String hora(int hora) {
        return String.format("%02dh", hora);
    }
}
