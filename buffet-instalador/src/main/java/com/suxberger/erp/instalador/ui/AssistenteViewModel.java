package com.suxberger.erp.instalador.ui;

import com.suxberger.erp.instalador.Contexto;
import com.suxberger.erp.instalador.FalhaNaInstalacao;
import com.suxberger.erp.instalador.Instalacao;
import com.suxberger.erp.instalador.Passo;
import com.suxberger.erp.instalador.Pastas;
import com.suxberger.erp.instalador.Respostas;
import com.suxberger.erp.licenca.ArquivoDeLicenca;
import com.suxberger.erp.licenca.Licenca;
import com.suxberger.erp.licenca.LicencaInvalida;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.PublicKey;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Function;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/**
 * Assistente de instalação: boas-vindas (instalar ou atualizar), perguntas ao técnico, confirmação, andamento e
 * resumo final com o que é preciso para parear os terminais.
 */
public class AssistenteViewModel {

    public enum Etapa {
        BOAS_VINDAS,
        PERGUNTAS,
        CONFIRMACAO,
        INSTALANDO,
        CONCLUIDO,
        FALHOU
    }

    public enum Situacao {
        PENDENTE,
        EXECUTANDO,
        OK,
        FALHOU
    }

    /** Linha da lista de passos na tela. */
    public record LinhaDoPasso(String nome, Situacao situacao) {}

    /** Cria o contexto com as respostas (real ou simulado, decidido pelo {@code Principal}). */
    public interface FabricaDeContexto extends Function<Respostas, Contexto> {}

    public final StringProperty restaurante = new SimpleStringProperty("");
    public final StringProperty porta = new SimpleStringProperty(String.valueOf(Respostas.PORTA_PADRAO));
    public final StringProperty senha = new SimpleStringProperty("");
    public final StringProperty confirmacaoDaSenha = new SimpleStringProperty("");
    public final StringProperty pin = new SimpleStringProperty("");
    public final StringProperty confirmacaoDoPin = new SimpleStringProperty("");
    public final StringProperty arquivoDeLicenca = new SimpleStringProperty("");
    public final StringProperty primeiroBackup = new SimpleStringProperty("15:30");
    public final StringProperty segundoBackup = new SimpleStringProperty("23:30");
    public final StringProperty diasDeBackup = new SimpleStringProperty("30");

    private final ObjectProperty<Etapa> etapa = new SimpleObjectProperty<>(Etapa.BOAS_VINDAS);
    private final StringProperty mensagem = new SimpleStringProperty("");
    private final ObservableList<LinhaDoPasso> passos = FXCollections.observableArrayList();
    private final ObservableList<String> registro = FXCollections.observableArrayList();
    private final ObjectProperty<Instalacao.Resumo> resumo = new SimpleObjectProperty<>();

    private final Pastas pastas;
    private final FabricaDeContexto contextos;
    private final String versao;
    private final Executor fundo;
    private final Executor naTela;
    private final boolean atualizacao;
    private Respostas respostas;
    private Licenca licenca;

    private final PublicKey chaveDaEmpresa;
    private final Clock relogio;

    public AssistenteViewModel(
            Pastas pastas,
            FabricaDeContexto contextos,
            String versao,
            Executor fundo,
            Executor naTela,
            PublicKey chaveDaEmpresa,
            Clock relogio) {
        this.chaveDaEmpresa = chaveDaEmpresa;
        this.relogio = relogio;
        this.pastas = pastas;
        this.contextos = contextos;
        this.versao = versao;
        this.fundo = fundo;
        this.naTela = naTela;
        this.atualizacao = Instalacao.jaInstalado(pastas);
    }

    public boolean atualizacao() {
        return atualizacao;
    }

    public String versao() {
        return versao;
    }

    public Pastas pastas() {
        return pastas;
    }

    /** Boas-vindas → perguntas (instalação nova) ou direto à confirmação (atualização). */
    public void comecar() {
        mensagem.set("");
        if (atualizacao) {
            respostas = Instalacao.respostasDaInstalacaoAnterior(pastas);
            etapa.set(Etapa.CONFIRMACAO);
        } else {
            etapa.set(Etapa.PERGUNTAS);
        }
    }

    public void voltar() {
        mensagem.set("");
        etapa.set(atualizacao || etapa.get() == Etapa.PERGUNTAS ? Etapa.BOAS_VINDAS : Etapa.PERGUNTAS);
    }

    /** Confere as respostas e vai para a confirmação; senão, explica o que corrigir. */
    public void conferir() {
        List<String> problemas = new ArrayList<>();
        Respostas lidas = ler(problemas);
        if (lidas != null) {
            problemas.addAll(lidas.problemas());
        }
        if (!senha.get().equals(confirmacaoDaSenha.get())) {
            problemas.add("A confirmação da senha de instalação não confere.");
        }
        if (!pin.get().equals(confirmacaoDoPin.get())) {
            problemas.add("A confirmação do PIN não confere.");
        }
        if (!problemas.isEmpty()) {
            mensagem.set(String.join("\n", problemas));
            return;
        }
        mensagem.set("");
        respostas = lidas;
        etapa.set(Etapa.CONFIRMACAO);
    }

    public Respostas respostas() {
        return respostas;
    }

    /** Executa os passos em segundo plano, atualizando a lista na tela. */
    public void instalar() {
        List<Passo> sequencia = atualizacao ? Instalacao.atualizacao(versao) : Instalacao.nova(versao);
        passos.setAll(sequencia.stream()
                .map(p -> new LinhaDoPasso(p.nome(), Situacao.PENDENTE))
                .toList());
        registro.clear();
        mensagem.set("");
        etapa.set(Etapa.INSTALANDO);
        Respostas desta = respostas;
        fundo.execute(() -> {
            Contexto contexto = contextos.apply(desta);
            if (atualizacao) {
                contexto.portaDoBanco(Instalacao.portaDoBancoInstalado(pastas));
            }
            try {
                Instalacao.Resumo pronto = Instalacao.executar(
                        sequencia,
                        contexto,
                        new Instalacao.Andamento() {
                            @Override
                            public void comecou(int indice, Passo passo) {
                                naTela.execute(
                                        () -> passos.set(indice, new LinhaDoPasso(passo.nome(), Situacao.EXECUTANDO)));
                            }

                            @Override
                            public void terminou(int indice, Passo passo) {
                                naTela.execute(() -> passos.set(indice, new LinhaDoPasso(passo.nome(), Situacao.OK)));
                            }
                        },
                        atualizacao);
                naTela.execute(() -> {
                    resumo.set(pronto);
                    etapa.set(Etapa.CONCLUIDO);
                });
            } catch (FalhaNaInstalacao e) {
                naTela.execute(() -> {
                    for (int i = 0; i < passos.size(); i++) {
                        if (passos.get(i).situacao() == Situacao.EXECUTANDO) {
                            passos.set(i, new LinhaDoPasso(passos.get(i).nome(), Situacao.FALHOU));
                        }
                    }
                    mensagem.set(e.getMessage());
                    etapa.set(Etapa.FALHOU);
                });
            }
        });
    }

    /** Linha do registro vinda do contexto (qualquer thread). */
    public void registrar(String linha) {
        naTela.execute(() -> registro.add(linha));
    }

    /** Pasta do registro da instalação, para mostrar na falha. */
    public Path pastaDosLogs() {
        return pastas.dados();
    }

    private Respostas ler(List<String> problemas) {
        int portaLida = numero(porta.get(), "A porta precisa ser um número.", problemas);
        String conteudoDaLicenca = lerLicenca(problemas);
        int diasLidos = numero(diasDeBackup.get(), "Dias de backup: informe um número.", problemas);
        List<LocalTime> horarios = new ArrayList<>();
        for (String texto : List.of(primeiroBackup.get(), segundoBackup.get())) {
            if (texto == null || texto.isBlank()) {
                continue;
            }
            try {
                horarios.add(LocalTime.parse(texto.strip().length() == 4 ? "0" + texto.strip() : texto.strip()));
            } catch (DateTimeParseException e) {
                problemas.add("Horário de backup inválido: \"" + texto + "\" (use HH:MM).");
            }
        }
        if (!problemas.isEmpty()) {
            return null;
        }
        return new Respostas(
                restaurante.get() == null ? "" : restaurante.get().strip(),
                portaLida,
                senha.get(),
                pin.get(),
                conteudoDaLicenca,
                horarios,
                diasLidos);
    }

    /** Lê o arquivo escolhido e confere a assinatura da empresa e a validade. */
    private String lerLicenca(List<String> problemas) {
        String caminho =
                arquivoDeLicenca.get() == null ? "" : arquivoDeLicenca.get().strip();
        if (caminho.isEmpty()) {
            problemas.add("Escolha o arquivo de licença do restaurante (enviado pela empresa).");
            return "";
        }
        try {
            String conteudo = Files.readString(Path.of(caminho));
            Licenca lida = ArquivoDeLicenca.ler(conteudo, chaveDaEmpresa);
            if (lida.situacao(LocalDate.now(relogio)) == Licenca.Situacao.VENCIDA) {
                problemas.add(
                        "A licença escolhida já está vencida (" + lida.validaAte() + "). Peça uma renovada à empresa.");
                return "";
            }
            licenca = lida;
            return conteudo;
        } catch (IOException e) {
            problemas.add("Não foi possível ler o arquivo de licença: " + e.getMessage());
        } catch (LicencaInvalida e) {
            problemas.add(e.getMessage());
        }
        return "";
    }

    /** A licença conferida, para a página de confirmação (nula na atualização). */
    public Licenca licenca() {
        return licenca;
    }

    private static int numero(String texto, String mensagem, List<String> problemas) {
        try {
            return Integer.parseInt(texto == null ? "" : texto.strip());
        } catch (NumberFormatException e) {
            problemas.add(mensagem);
            return 0;
        }
    }

    public ObjectProperty<Etapa> etapaProperty() {
        return etapa;
    }

    public StringProperty mensagemProperty() {
        return mensagem;
    }

    public ObservableList<LinhaDoPasso> passos() {
        return passos;
    }

    public ObservableList<String> registro() {
        return registro;
    }

    public ObjectProperty<Instalacao.Resumo> resumoProperty() {
        return resumo;
    }
}
