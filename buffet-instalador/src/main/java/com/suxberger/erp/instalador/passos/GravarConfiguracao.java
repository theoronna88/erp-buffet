package com.suxberger.erp.instalador.passos;

import com.suxberger.erp.instalador.Arquivos;
import com.suxberger.erp.instalador.Contexto;
import com.suxberger.erp.instalador.Passo;
import com.suxberger.erp.instalador.Pastas;
import com.suxberger.erp.instalador.Respostas;
import java.time.LocalDate;

/**
 * Grava o arquivo de licença, o {@code servidor.properties} (banco, porta, senha de instalação, licença, PIN do
 * Administrador, impressão real e logs) e o arquivo de senha do backup; os dois últimos legíveis só pelo sistema e pelos administradores.
 * O servidor instala a licença do arquivo na primeira subida.
 */
public class GravarConfiguracao implements Passo {

    @Override
    public String nome() {
        return "Gravar a configuração do servidor";
    }

    @Override
    public void executar(Contexto contexto) {
        Pastas pastas = contexto.pastas();
        Arquivos.criarPasta(pastas.logs());
        Arquivos.gravar(pastas.licenca(), contexto.respostas().licenca().strip() + "\n");
        Arquivos.gravar(pastas.arquivoDeConfiguracao(), conteudo(contexto));
        Arquivos.protegerSegredo(contexto, pastas.arquivoDeConfiguracao());
        Arquivos.gravar(
                pastas.senhaDoBackup(),
                "localhost:" + contexto.portaDoBanco() + ":buffet:buffet:" + contexto.senhaDoBuffet() + "\n");
        Arquivos.protegerSegredo(contexto, pastas.senhaDoBackup());
        contexto.registrar("Configuração em " + pastas.arquivoDeConfiguracao());
    }

    static String conteudo(Contexto contexto) {
        Respostas r = contexto.respostas();
        Pastas pastas = contexto.pastas();
        return """
                # ERP Buffet — configuração do servidor, gravada pelo instalador em %s.
                # Contém senhas: legível só pelo sistema e pelos administradores. Não copie para fora da máquina.
                buffet.restaurante.nome=%s
                server.port=%d
                spring.datasource.url=jdbc:postgresql://localhost:%d/buffet
                spring.datasource.username=buffet
                spring.datasource.password=%s
                buffet.instalacao.senha=%s
                buffet.licenca.arquivo=%s
                buffet.atualizacoes.pasta=%s
                buffet.backup.pasta=%s
                buffet.acesso.pin-inicial=%s
                # REAL: os terminais imprimem nas térmicas cadastradas; SIMULADA: grava as impressões em arquivo.
                buffet.impressao.modo=REAL
                logging.file.name=%s
                """.formatted(
                        LocalDate.now(),
                        escapar(r.restaurante().strip()),
                        r.porta(),
                        contexto.portaDoBanco(),
                        contexto.senhaDoBuffet(),
                        escapar(r.senhaInstalacao()),
                        pastas.licenca().toString().replace('\\', '/'),
                        pastas.atualizacoes().toString().replace('\\', '/'),
                        pastas.backup().toString().replace('\\', '/'),
                        r.pinAdministrador(),
                        pastas.logs().resolve("servidor.log").toString().replace('\\', '/'));
    }

    /** Arquivo .properties: barra invertida, dois-pontos, igual e caracteres fora do ASCII precisam de escape. */
    static String escapar(String valor) {
        StringBuilder escapado = new StringBuilder();
        for (char c : valor.toCharArray()) {
            switch (c) {
                case '\\' -> escapado.append("\\\\");
                case '=', ':', '#', '!' -> escapado.append('\\').append(c);
                default -> {
                    if (c > 0x7E) {
                        escapado.append(String.format("\\u%04x", (int) c));
                    } else {
                        escapado.append(c);
                    }
                }
            }
        }
        return escapado.toString();
    }
}
