package com.suxberger.erp.instalador.passos;

import com.suxberger.erp.instalador.Arquivos;
import com.suxberger.erp.instalador.Contexto;
import com.suxberger.erp.instalador.Instalacao;
import com.suxberger.erp.instalador.Passo;
import com.suxberger.erp.instalador.Pastas;

/**
 * Registra o servidor como serviço do Windows (WinSW): início automático depois do banco, reinício sozinho em
 * falha, logs do serviço com rotação.
 */
public class RegistrarServico implements Passo {

    @Override
    public String nome() {
        return "Registrar o serviço do servidor";
    }

    @Override
    public void executar(Contexto contexto) {
        Pastas pastas = contexto.pastas();
        Arquivos.gravar(pastas.servidor().resolve(Instalacao.SERVICO_SERVIDOR + ".xml"), xml(pastas));
        contexto.exigir(
                "Não foi possível registrar o serviço do servidor",
                pastas.servico().toString(),
                "install");
    }

    static String xml(Pastas pastas) {
        return """
                <!-- ERP Buffet: serviço do servidor (WinSW), gravado pelo instalador. -->
                <service>
                  <id>%s</id>
                  <name>ERP Buffet - Servidor</name>
                  <description>Servidor do ERP Buffet: os terminais do restaurante se conectam a ele.</description>
                  <executable>%%BASE%%\\runtime\\bin\\java.exe</executable>
                  <arguments>-Xms256m -Xmx1g -Dfile.encoding=UTF-8 -Dbuffet.config="%s" -jar "%%BASE%%\\buffet-servidor.jar"</arguments>
                  <workingdirectory>%%BASE%%</workingdirectory>
                  <startmode>Automatic</startmode>
                  <delayedAutoStart>true</delayedAutoStart>
                  <depend>%s</depend>
                  <onfailure action="restart" delay="10 sec"/>
                  <onfailure action="restart" delay="30 sec"/>
                  <onfailure action="restart" delay="60 sec"/>
                  <resetfailure>1 hour</resetfailure>
                  <stoptimeout>30 sec</stoptimeout>
                  <logpath>%s</logpath>
                  <log mode="roll-by-size">
                    <sizeThreshold>10240</sizeThreshold>
                    <keepFiles>8</keepFiles>
                  </log>
                </service>
                """.formatted(
                Instalacao.SERVICO_SERVIDOR, pastas.arquivoDeConfiguracao(), Instalacao.SERVICO_BANCO, pastas.logs());
    }
}
