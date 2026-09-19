package com.suxberger.erp.instalador;

import com.suxberger.erp.instalador.passos.AgendarBackup;
import com.suxberger.erp.instalador.passos.Concluir;
import com.suxberger.erp.instalador.passos.CopiarArquivos;
import com.suxberger.erp.instalador.passos.CriarBanco;
import com.suxberger.erp.instalador.passos.GravarConfiguracao;
import com.suxberger.erp.instalador.passos.IniciarServidor;
import com.suxberger.erp.instalador.passos.LiberarFirewall;
import com.suxberger.erp.instalador.passos.PararServidor;
import com.suxberger.erp.instalador.passos.PublicarInstaladorDoTerminal;
import com.suxberger.erp.instalador.passos.RegistrarServico;
import com.suxberger.erp.instalador.passos.VerificarRequisitos;
import java.nio.file.Files;
import java.util.List;

/** A sequência de passos da instalação nova e da atualização. Para no primeiro passo que falhar. */
public class Instalacao {

    public static final String SERVICO_BANCO = "ErpBuffetBanco";
    public static final String SERVICO_SERVIDOR = "ErpBuffetServidor";

    /** Acompanha o andamento, para a tela. */
    public interface Andamento {
        void comecou(int indice, Passo passo);

        void terminou(int indice, Passo passo);
    }

    /** Resultado mostrado ao técnico no fim: o que ele precisa para parear os terminais. */
    public record Resumo(String nomeDaMaquina, int porta, String senhaInstalacao, boolean atualizacao) {}

    private Instalacao() {}

    /** Já instalado: existe a configuração gravada por uma instalação anterior. */
    public static boolean jaInstalado(Pastas pastas) {
        return Files.exists(pastas.arquivoDeConfiguracao());
    }

    /**
     * Para a atualização: porta do servidor, porta do banco e restaurante lidos da configuração gravada na instalação
     * anterior (o técnico não responde nada de novo).
     */
    public static Respostas respostasDaInstalacaoAnterior(Pastas pastas) {
        java.util.Properties configuracao = new java.util.Properties();
        try (java.io.Reader leitor = Files.newBufferedReader(pastas.arquivoDeConfiguracao())) {
            configuracao.load(leitor);
        } catch (java.io.IOException e) {
            throw new FalhaNaInstalacao(
                    "Não foi possível ler a configuração da instalação anterior: " + e.getMessage(), e);
        }
        return new Respostas(
                configuracao.getProperty("buffet.restaurante.nome", ""),
                Integer.parseInt(configuracao.getProperty("server.port", String.valueOf(Respostas.PORTA_PADRAO))),
                "",
                "",
                "",
                Respostas.BACKUP_PADRAO,
                30);
    }

    /** Porta do banco gravada na URL da configuração ({@code jdbc:postgresql://localhost:5433/buffet}). */
    public static int portaDoBancoInstalado(Pastas pastas) {
        java.util.regex.Matcher porta = java.util.regex.Pattern.compile("localhost:(\\d+)/")
                .matcher(Arquivos.ler(pastas.arquivoDeConfiguracao()));
        return porta.find() ? Integer.parseInt(porta.group(1)) : 5432;
    }

    public static List<Passo> nova(String versao) {
        return List.of(
                new VerificarRequisitos(),
                new CopiarArquivos(false),
                new CriarBanco(),
                new GravarConfiguracao(),
                new PublicarInstaladorDoTerminal(),
                new RegistrarServico(),
                new IniciarServidor(),
                new LiberarFirewall(),
                new AgendarBackup(),
                new Concluir(versao));
    }

    /** Troca só o servidor (jar e runtime); banco, configuração e backups ficam. */
    public static List<Passo> atualizacao(String versao) {
        return List.of(
                new PararServidor(),
                new CopiarArquivos(true),
                new PublicarInstaladorDoTerminal(),
                new IniciarServidor(),
                new Concluir(versao));
    }

    /**
     * Executa os passos em ordem.
     *
     * @throws FalhaNaInstalacao no primeiro passo que falhar, com o nome dele na mensagem
     */
    public static Resumo executar(List<Passo> passos, Contexto contexto, Andamento andamento, boolean atualizacao) {
        for (int i = 0; i < passos.size(); i++) {
            Passo passo = passos.get(i);
            andamento.comecou(i, passo);
            contexto.registrar("== " + passo.nome());
            try {
                passo.executar(contexto);
            } catch (FalhaNaInstalacao e) {
                contexto.registrar("FALHOU: " + e.getMessage());
                throw e;
            } catch (Exception e) {
                contexto.registrar("FALHOU: " + e);
                throw new FalhaNaInstalacao(passo.nome() + ": " + e.getMessage(), e);
            }
            andamento.terminou(i, passo);
        }
        return new Resumo(
                contexto.nomeDaMaquina(),
                contexto.respostas().porta(),
                contexto.respostas().senhaInstalacao(),
                atualizacao);
    }
}
