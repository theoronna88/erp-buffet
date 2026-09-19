package com.suxberger.erp.instalador.passos;

import com.suxberger.erp.instalador.Arquivos;
import com.suxberger.erp.instalador.Contexto;
import com.suxberger.erp.instalador.Passo;
import java.time.LocalDateTime;

/** Descobre o nome da máquina (que os terminais vão digitar) e grava um registro da instalação, sem senhas. */
public class Concluir implements Passo {

    private final String versao;

    public Concluir(String versao) {
        this.versao = versao;
    }

    @Override
    public String nome() {
        return "Concluir";
    }

    @Override
    public void executar(Contexto contexto) {
        String nome = contexto.tentar("hostname").saida().strip();
        if (nome.isBlank()) {
            nome = System.getenv().getOrDefault("COMPUTERNAME", "este-computador");
        }
        contexto.nomeDaMaquina(nome.toUpperCase());
        Arquivos.gravar(contexto.pastas().configuracao().resolve("instalacao.txt"), """
                ERP Buffet - servidor instalado
                Data: %s
                Versão: %s
                Restaurante: %s
                Nome do servidor (para os terminais): %s
                Porta: %d
                Banco: serviço ErpBuffetBanco, porta %d (só nesta máquina)
                Backups: %s
                A senha de instalação fica com o técnico; ela não é gravada aqui.
                """.formatted(
                        LocalDateTime.now().withNano(0),
                        versao,
                        contexto.respostas().restaurante(),
                        contexto.nomeDaMaquina(),
                        contexto.respostas().porta(),
                        contexto.portaDoBanco(),
                        contexto.pastas().backup()));
    }
}
