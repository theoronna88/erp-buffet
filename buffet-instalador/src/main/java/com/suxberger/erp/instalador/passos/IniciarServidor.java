package com.suxberger.erp.instalador.passos;

import com.suxberger.erp.instalador.Contexto;
import com.suxberger.erp.instalador.FalhaNaInstalacao;
import com.suxberger.erp.instalador.Passo;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Inicia o serviço e espera o servidor responder: a primeira subida cria as tabelas e o Administrador. Na simulação,
 * não há servidor para esperar.
 */
public class IniciarServidor implements Passo {

    static final Duration LIMITE = Duration.ofMinutes(3);

    @Override
    public String nome() {
        return "Iniciar o servidor";
    }

    @Override
    public void executar(Contexto contexto) {
        contexto.exigir(
                "Não foi possível iniciar o serviço do servidor",
                contexto.pastas().servico().toString(),
                "start");
        if (contexto.simulacao()) {
            contexto.registrar("Simulação: não há servidor para esperar.");
            return;
        }
        URI saude = URI.create("http://localhost:" + contexto.respostas().porta() + "/actuator/health");
        HttpClient http =
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        boolean respondeu = contexto.espera().ate(LIMITE, () -> {
            try {
                return http.send(
                                        HttpRequest.newBuilder(saude)
                                                .timeout(Duration.ofSeconds(3))
                                                .build(),
                                        HttpResponse.BodyHandlers.discarding())
                                .statusCode()
                        == 200;
            } catch (Exception e) {
                return false;
            }
        });
        if (!respondeu) {
            throw new FalhaNaInstalacao("O servidor não respondeu em " + LIMITE.toMinutes()
                    + " minutos. Veja os logs em " + contexto.pastas().logs());
        }
        contexto.registrar("Servidor respondendo em " + saude);
    }
}
