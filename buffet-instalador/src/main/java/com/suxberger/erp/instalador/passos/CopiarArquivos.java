package com.suxberger.erp.instalador.passos;

import com.suxberger.erp.instalador.Arquivos;
import com.suxberger.erp.instalador.Contexto;
import com.suxberger.erp.instalador.Instalacao;
import com.suxberger.erp.instalador.Passo;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Copia o PostgreSQL e o servidor (jar e runtime Java próprio) do pacote para Arquivos de Programas. Com
 * {@code soServidor}, só o servidor (atualização: banco e dados ficam como estão).
 */
public class CopiarArquivos implements Passo {

    private final boolean soServidor;

    public CopiarArquivos(boolean soServidor) {
        this.soServidor = soServidor;
    }

    @Override
    public String nome() {
        return soServidor ? "Copiar a nova versão do servidor" : "Copiar os programas";
    }

    @Override
    public void executar(Contexto contexto) throws Exception {
        Path pacote = contexto.pacote();
        if (contexto.simulacao() && !Files.exists(pacote.resolve("servidor"))) {
            contexto.registrar("Simulação: pacote vazio em " + pacote + "; copiando só a estrutura.");
            Files.createDirectories(pacote.resolve("pgsql/bin"));
            Files.createDirectories(pacote.resolve("servidor/runtime/bin"));
            Files.writeString(pacote.resolve("servidor/buffet-servidor.jar"), "simulação");
            Files.writeString(pacote.resolve("winsw.exe"), "simulação");
        }
        if (!soServidor) {
            Arquivos.copiarPasta(pacote.resolve("pgsql"), contexto.pastas().pgsql());
        }
        Arquivos.copiarPasta(pacote.resolve("servidor"), contexto.pastas().servidor());
        Files.copy(
                pacote.resolve("winsw.exe"),
                contexto.pastas().servidor().resolve(Instalacao.SERVICO_SERVIDOR + ".exe"),
                StandardCopyOption.REPLACE_EXISTING);
        contexto.registrar("Programas em " + contexto.pastas().programa());
    }
}
