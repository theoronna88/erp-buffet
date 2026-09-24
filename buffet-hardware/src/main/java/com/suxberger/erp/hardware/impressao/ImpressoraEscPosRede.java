package com.suxberger.erp.hardware.impressao;

import com.suxberger.erp.hardware.ErroDeHardware;
import java.io.IOException;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.NoRouteToHostException;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Térmica de rede com IP fixo (porta 9100, "RAW"). Pode ser compartilhada por vários terminais: a conexão é aberta
 * por impressão e fechada em seguida. Se a impressora recusar ou não atender (ocupada com outro terminal), tenta de
 * novo até o prazo de {@link Tempos#insistir()}. Depois que os bytes começaram a sair, não repete: repetir poderia
 * imprimir o comprovante duas vezes.
 */
public class ImpressoraEscPosRede extends ImpressoraEscPos {

    private static final Logger log = LoggerFactory.getLogger(ImpressoraEscPosRede.class);

    /**
     * @param conexao espera por tentativa de conexão
     * @param insistir prazo total para conseguir conectar
     * @param pausa entre tentativas
     */
    public record Tempos(Duration conexao, Duration insistir, Duration pausa) {
        public static final Tempos PADRAO =
                new Tempos(Duration.ofSeconds(3), Duration.ofSeconds(10), Duration.ofMillis(500));
    }

    private final String ip;
    private final int porta;
    private final Tempos tempos;

    public ImpressoraEscPosRede(String nome, String ip, int porta, int colunas, boolean cortarPapel) {
        this(nome, ip, porta, colunas, cortarPapel, Tempos.PADRAO);
    }

    public ImpressoraEscPosRede(String nome, String ip, int porta, int colunas, boolean cortarPapel, Tempos tempos) {
        super(nome, colunas, cortarPapel);
        if (ip == null || ip.isBlank()) {
            throw new ErroDeHardware("Impressora " + nome + " sem IP cadastrado.");
        }
        this.ip = ip.strip();
        this.porta = porta;
        this.tempos = tempos;
    }

    @Override
    protected String destino() {
        return ip + ":" + porta;
    }

    @Override
    protected void enviar(byte[] bytes) {
        Instant limite = Instant.now().plus(tempos.insistir());
        int tentativa = 1;
        while (true) {
            try (Socket socket = new Socket()) {
                socket.connect(
                        new InetSocketAddress(ip, porta), (int) tempos.conexao().toMillis());
                escrever(socket, bytes);
                return;
            } catch (UnknownHostException e) {
                throw new ErroDeHardware("Endereço inválido da impressora " + nome + ": " + ip + ".", e);
            } catch (ConnectException | SocketTimeoutException | NoRouteToHostException e) {
                if (Instant.now().plus(tempos.pausa()).isAfter(limite)) {
                    throw new ErroDeHardware(
                            "A impressora " + nome + " (" + destino() + ") não respondeu: desligada, sem papel, "
                                    + "fora da rede ou ocupada.",
                            e);
                }
                log.debug("Impressora {} não atendeu (tentativa {}): {}", destino(), tentativa++, e.getMessage());
                esperar(tempos.pausa());
            } catch (IOException e) {
                throw new ErroDeHardware("Falha ao enviar à impressora " + nome + " (" + destino() + ").", e);
            }
        }
    }

    private static void escrever(Socket socket, byte[] bytes) throws IOException {
        try {
            OutputStream saida = socket.getOutputStream();
            saida.write(bytes);
            saida.flush();
            socket.shutdownOutput();
        } catch (IOException e) {
            // Já conectou: a falha é no meio do envio e não pode ser repetida.
            throw new IOException("Conexão interrompida durante a impressão", e);
        }
    }

    private static void esperar(Duration pausa) {
        try {
            Thread.sleep(pausa);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ErroDeHardware("Impressão interrompida.", e);
        }
    }
}
