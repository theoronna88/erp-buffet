package com.suxberger.erp.terminal.telas.relatorios;

import static org.assertj.core.api.Assertions.assertThat;

import com.suxberger.erp.contrato.relatorios.RelatorioDeVendas;
import com.suxberger.erp.contrato.vendas.FormaPagamento;
import com.suxberger.erp.terminal.impressao.PdfSimples;
import com.suxberger.erp.terminal.ui.Tarefas;
import com.suxberger.erp.terminal.ui.TratamentoDeErros;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RelatoriosViewModelTest {

    private static final Clock RELOGIO =
            Clock.fixed(Instant.parse("2026-09-18T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private static final LocalDate HOJE = LocalDate.of(2026, 9, 18);

    private final List<String> consultas = new ArrayList<>();
    private final List<byte[]> impressos = new ArrayList<>();
    private RuntimeException falhaDaA4;

    private final RelatoriosViewModel modelo = new RelatoriosViewModel(
            (de, ate) -> {
                consultas.add(de + " " + ate);
                return relatorio(de, ate);
            },
            Tarefas.sincronas(),
            TratamentoDeErros.soMensagens(),
            (nome, pdf) -> {
                if (falhaDaA4 != null) {
                    throw falhaDaA4;
                }
                impressos.add(pdf);
            },
            () -> "Gerência",
            RELOGIO);

    @TempDir
    Path pasta;

    @Test
    void comecaEmHojeEGeraOPeriodoEscolhido() {
        assertThat(modelo.deProperty().get()).isEqualTo(HOJE);

        modelo.deProperty().set(HOJE.minusDays(6));
        modelo.gerar();

        assertThat(consultas).containsExactly("2026-09-12 2026-09-18");
        assertThat(modelo.relatorioProperty().get().resumo().comandas()).isEqualTo(2);
        assertThat(modelo.nomeDoArquivo()).isEqualTo("vendas-20260912-a-20260918.csv");
    }

    @Test
    void periodoInvertidoNaoConsulta() {
        modelo.deProperty().set(HOJE.plusDays(1));

        modelo.gerar();

        assertThat(consultas).isEmpty();
        assertThat(modelo.mensagemProperty().get()).isEqualTo("A data final é anterior à inicial.");
    }

    @Test
    void exportaCsvParaPlanilhaEmPortugues() throws Exception {
        modelo.gerar();
        Path arquivo = pasta.resolve(modelo.nomeDoArquivo());

        modelo.exportarCsv(arquivo);

        String csv = Files.readString(arquivo, StandardCharsets.UTF_8);
        assertThat(csv).startsWith("﻿Relatório de vendas;18/09/2026 a 18/09/2026");
        assertThat(csv).contains("Total vendido;60,97\r\n");
        assertThat(csv).contains("Peso vendido (kg);0,820\r\n");
        assertThat(csv).contains("Pix;1;40,00\r\n");
        assertThat(csv).as("campo com ponto e vírgula vai entre aspas").contains("\"Troca; cliente pediu\"");
        assertThat(modelo.mensagemProperty().get()).startsWith("Exportado para");
    }

    @Test
    void imprimeNaA4ESemA4AvisaAFalha() {
        modelo.imprimirA4();
        assertThat(modelo.mensagemProperty().get()).isEqualTo("Gere o relatório antes de imprimir.");

        modelo.gerar();
        modelo.imprimirA4();
        assertThat(new String(impressos.getFirst(), StandardCharsets.ISO_8859_1))
                .startsWith("%PDF-1.4")
                .contains("RELATÓRIO DE VENDAS");

        falhaDaA4 = new IllegalStateException("nenhuma impressora A4 configurada neste terminal");
        modelo.imprimirA4();
        assertThat(modelo.mensagemProperty().get()).contains("nenhuma impressora A4");
    }

    @Test
    void pdfLongoTemVariasPaginas() {
        List<String> linhas =
                IntStream.range(0, 150).mapToObj(i -> "linha " + i).toList();

        String pdf = new String(PdfSimples.documento(linhas), StandardCharsets.ISO_8859_1);

        assertThat(pdf).contains("/Count 3");
    }

    private static RelatorioDeVendas relatorio(LocalDate de, LocalDate ate) {
        return new RelatorioDeVendas(
                de,
                ate,
                new RelatorioDeVendas.Resumo(
                        2,
                        new BigDecimal("60.97"),
                        new BigDecimal("30.49"),
                        820,
                        new BigDecimal("4.85"),
                        1,
                        new BigDecimal("8.50")),
                List.of(new RelatorioDeVendas.PorHora(12, 2, new BigDecimal("60.97"))),
                List.of(
                        new RelatorioDeVendas.PorForma(FormaPagamento.PIX, 1, new BigDecimal("40.00")),
                        new RelatorioDeVendas.PorForma(FormaPagamento.DINHEIRO, 1, new BigDecimal("20.97"))),
                List.of(new RelatorioDeVendas.PorOperador("Carlos", 2, new BigDecimal("60.97"))),
                List.of(new RelatorioDeVendas.ItemCancelado(
                        Instant.parse("2026-09-18T15:00:00Z"),
                        51,
                        "Suco",
                        new BigDecimal("8.50"),
                        "Troca; cliente pediu",
                        "Carlos",
                        "Gabriela")),
                List.of(),
                List.of());
    }
}
