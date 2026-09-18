package com.suxberger.erp.terminal.hardware;

import com.suxberger.erp.contrato.hardware.ResultadoTesteHardware;
import com.suxberger.erp.contrato.hardware.TipoTesteHardware;
import com.suxberger.erp.hardware.balanca.LeituraPeso;
import com.suxberger.erp.hardware.impressao.Impressora;
import com.suxberger.erp.hardware.impressao.ImpressoraA4;
import com.suxberger.erp.terminal.impressao.Layouts;
import com.suxberger.erp.terminal.impressao.PdfSimples;
import com.suxberger.erp.terminal.ui.Formatos;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/**
 * Executa neste terminal o teste de hardware pedido remotamente pelo técnico e descreve o resultado. Bloqueante:
 * rode fora da thread do JavaFX.
 */
public class ExecutorDeTestes {

    private final GerenciadorHardware hardware;
    private final Supplier<String> nomeDoTerminal;
    private final Duration esperaDaBalanca;

    public ExecutorDeTestes(GerenciadorHardware hardware, Supplier<String> nomeDoTerminal, Duration esperaDaBalanca) {
        this.hardware = hardware;
        this.nomeDoTerminal = nomeDoTerminal;
        this.esperaDaBalanca = esperaDaBalanca;
    }

    public ResultadoTesteHardware executar(TipoTesteHardware tipo) {
        try {
            return switch (tipo) {
                case IMPRIMIR_TESTE -> imprimir();
                case ABRIR_GAVETA -> gaveta();
                case LER_BALANCA -> balanca();
            };
        } catch (RuntimeException e) {
            return new ResultadoTesteHardware(false, "Falha: " + e.getMessage());
        }
    }

    /** Uma página em cada impressora térmica (por finalidade: comprovante e ticket) e na A4. */
    private ResultadoTesteHardware imprimir() {
        List<String> relato = new ArrayList<>();
        boolean tudoOk = true;
        boolean alguma = false;
        for (GerenciadorHardware.Finalidade finalidade :
                List.of(GerenciadorHardware.Finalidade.COMPROVANTE, GerenciadorHardware.Finalidade.TICKET_PESAGEM)) {
            Optional<Impressora> termica = hardware.impressora(finalidade);
            if (termica.isEmpty()) {
                continue;
            }
            alguma = true;
            String uso = nome(finalidade);
            try {
                termica.get().imprimir(Layouts.paginaDeTeste(nomeDoTerminal.get(), uso));
                relato.add("Térmica do " + uso + ": impressa");
            } catch (RuntimeException e) {
                tudoOk = false;
                relato.add("Térmica do " + uso + ": falhou — " + e.getMessage());
            }
        }
        Optional<ImpressoraA4> a4 = hardware.impressoraA4();
        if (a4.isPresent()) {
            alguma = true;
            try {
                a4.get()
                        .imprimirPdf(
                                "Página de teste",
                                PdfSimples.umaPagina(List.of(
                                        "Página de teste — impressora A4",
                                        "Terminal: " + nomeDoTerminal.get(),
                                        Formatos.dataHora(Instant.now()))));
                relato.add("A4: impressa");
            } catch (RuntimeException e) {
                tudoOk = false;
                relato.add("A4: falhou — " + e.getMessage());
            }
        }
        if (!alguma) {
            return new ResultadoTesteHardware(false, "Nenhuma impressora configurada neste terminal.");
        }
        return new ResultadoTesteHardware(tudoOk, String.join("; ", relato) + ".");
    }

    private ResultadoTesteHardware gaveta() {
        Optional<Impressora> impressora = hardware.impressora(GerenciadorHardware.Finalidade.GAVETA);
        if (impressora.isEmpty()) {
            return new ResultadoTesteHardware(false, "Nenhuma gaveta configurada neste terminal.");
        }
        impressora.get().abrirGaveta();
        return new ResultadoTesteHardware(true, "Pulso de abertura enviado à gaveta.");
    }

    private ResultadoTesteHardware balanca() {
        if (hardware.configuracaoDaBalanca().isEmpty()) {
            return new ResultadoTesteHardware(false, "Nenhuma balança configurada neste terminal.");
        }
        CompletableFuture<LeituraPeso> primeira = new CompletableFuture<>();
        Runnable parar = hardware.ouvirBalanca(primeira::complete);
        try {
            LeituraPeso leitura = primeira.get(esperaDaBalanca.toMillis(), TimeUnit.MILLISECONDS);
            return switch (leitura) {
                case LeituraPeso.Estavel e ->
                    new ResultadoTesteHardware(true, "Peso estável: " + Formatos.peso(e.gramas()) + ".");
                case LeituraPeso.Instavel i ->
                    new ResultadoTesteHardware(true, "Balança respondeu: peso instável (prato em movimento).");
                case LeituraPeso.Negativo n ->
                    new ResultadoTesteHardware(true, "Balança respondeu: peso negativo (tara).");
                case LeituraPeso.Sobrecarga s -> new ResultadoTesteHardware(true, "Balança respondeu: sobrecarga.");
                case LeituraPeso.SemResposta s ->
                    new ResultadoTesteHardware(false, "A balança não respondeu (desligada ou cabo solto).");
            };
        } catch (TimeoutException e) {
            return new ResultadoTesteHardware(
                    false,
                    "Nenhuma leitura da balança em " + esperaDaBalanca.toSeconds() + " s. "
                            + hardware.estadoDaBalanca().descricao());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new ResultadoTesteHardware(false, "Teste interrompido.");
        } catch (ExecutionException e) {
            return new ResultadoTesteHardware(false, "Falha: " + e.getCause().getMessage());
        } finally {
            parar.run();
        }
    }

    private static String nome(GerenciadorHardware.Finalidade finalidade) {
        return switch (finalidade) {
            case COMPROVANTE -> "comprovante";
            case TICKET_PESAGEM -> "ticket de pesagem";
            case GAVETA -> "gaveta";
        };
    }
}
