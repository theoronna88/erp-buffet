package com.suxberger.erp.instalador.passos;

import com.suxberger.erp.instalador.Contexto;
import com.suxberger.erp.instalador.FalhaNaInstalacao;
import com.suxberger.erp.instalador.Passo;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.util.function.IntPredicate;

/** Administrador, pacote completo, porta do servidor livre e uma porta livre para o banco. */
public class VerificarRequisitos implements Passo {

    private final IntPredicate portaLivre;

    public VerificarRequisitos() {
        this(VerificarRequisitos::livre);
    }

    public VerificarRequisitos(IntPredicate portaLivre) {
        this.portaLivre = portaLivre;
    }

    @Override
    public String nome() {
        return "Verificar a máquina";
    }

    @Override
    public void executar(Contexto contexto) {
        contexto.exigir(
                "O instalador precisa ser executado como administrador (botão direito → Executar como administrador)",
                "net",
                "session");
        if (!contexto.simulacao()) {
            for (String parte : new String[] {
                "pgsql/bin/initdb.exe", "servidor/buffet-servidor.jar", "servidor/runtime", "winsw.exe"
            }) {
                if (!Files.exists(contexto.pacote().resolve(parte))) {
                    throw new FalhaNaInstalacao("O pacote do instalador está incompleto (falta " + parte
                            + "). Extraia o .zip inteiro antes de executar.");
                }
            }
        }
        int porta = contexto.respostas().porta();
        if (!portaLivre.test(porta)) {
            throw new FalhaNaInstalacao("A porta " + porta + " já está em uso nesta máquina. Escolha outra.");
        }
        for (int banco = 5432; banco < 5450; banco++) {
            if (banco != porta && portaLivre.test(banco)) {
                contexto.portaDoBanco(banco);
                contexto.registrar("Banco na porta " + banco + " (só nesta máquina).");
                return;
            }
        }
        throw new FalhaNaInstalacao("Nenhuma porta livre entre 5432 e 5449 para o banco de dados.");
    }

    static boolean livre(int porta) {
        try (ServerSocket socket = new ServerSocket(porta, 1, InetAddress.getLoopbackAddress())) {
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
