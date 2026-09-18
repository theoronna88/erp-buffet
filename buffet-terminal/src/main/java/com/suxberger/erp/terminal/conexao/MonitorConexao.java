package com.suxberger.erp.terminal.conexao;

import com.suxberger.erp.terminal.api.ObservadorDeConexao;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Estado da conexão com o servidor (seção 5.4 do plano). Qualquer falha de rede, vinda do REST ou do WebSocket,
 * leva a {@link EstadoConexao#RECONECTANDO}; o monitor tenta de novo sozinho com intervalo crescente (1 s, 2 s, 5 s,
 * depois a cada 5 s) e, ao voltar, avisa os ouvintes para descartarem o estado em memória e recarregarem do servidor.
 *
 * <p>As propriedades JavaFX são atualizadas pelo executor da interface; a lógica roda no {@link Agendador}.
 */
public class MonitorConexao implements ObservadorDeConexao {

    private static final Logger log = LoggerFactory.getLogger(MonitorConexao.class);
    private static final List<Duration> ATRASOS =
            List.of(Duration.ofSeconds(1), Duration.ofSeconds(2), Duration.ofSeconds(5));

    private final Agendador agendador;
    private final Executor interfaceGrafica;
    private final ReadOnlyObjectWrapper<EstadoConexao> estado = new ReadOnlyObjectWrapper<>(EstadoConexao.CONECTANDO);
    private final ReadOnlyIntegerWrapper tentativasFalhas = new ReadOnlyIntegerWrapper();
    private final List<Runnable> aoConectar = new CopyOnWriteArrayList<>();
    private final List<Runnable> aoRecusar = new CopyOnWriteArrayList<>();

    private Conector conector;
    private EstadoConexao estadoAtual = EstadoConexao.CONECTANDO;
    private int falhasSeguidas;
    private int atrasosUsados;
    private boolean tentativaAgendada;

    public MonitorConexao(Agendador agendador, Executor interfaceGrafica) {
        this.agendador = agendador;
        this.interfaceGrafica = interfaceGrafica;
    }

    public void definirConector(Conector conector) {
        this.conector = conector;
    }

    /** Estado para as telas (atualizado na thread da interface). */
    public ReadOnlyObjectProperty<EstadoConexao> estadoProperty() {
        return estado.getReadOnlyProperty();
    }

    public ReadOnlyIntegerProperty tentativasFalhasProperty() {
        return tentativasFalhas.getReadOnlyProperty();
    }

    /** Chamado a cada conexão bem-sucedida, inclusive a primeira: é a hora de recarregar a tela do servidor. */
    public void aoConectar(Runnable ouvinte) {
        aoConectar.add(ouvinte);
    }

    /** Chamado quando o servidor recusa o terminal: o monitor para de tentar (é preciso parear de novo). */
    public void aoRecusar(Runnable ouvinte) {
        aoRecusar.add(ouvinte);
    }

    public void iniciar() {
        agendarTentativa(Duration.ZERO);
    }

    public synchronized EstadoConexao estadoAtual() {
        return estadoAtual;
    }

    /** Bloqueia a thread atual (nunca a do JavaFX) até o servidor voltar. */
    public synchronized void aguardarConexao() throws InterruptedException {
        while (estadoAtual != EstadoConexao.CONECTADO) {
            wait();
        }
    }

    @Override
    public void servidorRespondeu() {
        // O WebSocket é quem confirma a volta; uma resposta REST isolada não muda o estado.
    }

    @Override
    public void servidorNaoRespondeu(Throwable causa) {
        perdeuConexao(causa);
    }

    public void perdeuConexao(Throwable causa) {
        synchronized (this) {
            if (estadoAtual != EstadoConexao.CONECTADO) {
                return;
            }
            log.warn("Servidor indisponível: {}", causa.toString());
            mudarEstado(EstadoConexao.RECONECTANDO);
            falhasSeguidas = 0;
            atrasosUsados = 0;
        }
        conector.desconectar();
        agendarTentativa(proximoAtraso());
    }

    private void agendarTentativa(Duration atraso) {
        synchronized (this) {
            if (tentativaAgendada) {
                return;
            }
            tentativaAgendada = true;
        }
        agendador.agendar(this::tentar, atraso);
    }

    private void tentar() {
        synchronized (this) {
            tentativaAgendada = false;
        }
        try {
            conector.conectar();
        } catch (ConexaoRecusadaException e) {
            log.warn("Servidor recusou o terminal: {}", e.getMessage());
            interfaceGrafica.execute(() -> aoRecusar.forEach(Runnable::run));
            return;
        } catch (RuntimeException e) {
            int falhas;
            Duration atraso;
            synchronized (this) {
                falhas = ++falhasSeguidas;
                atraso = proximoAtraso();
            }
            atualizarTentativas(falhas);
            log.info("Servidor indisponível (tentativa {}); nova tentativa em {} s", falhas, atraso.toSeconds());
            agendarTentativa(atraso);
            return;
        }
        synchronized (this) {
            falhasSeguidas = 0;
            atrasosUsados = 0;
            mudarEstado(EstadoConexao.CONECTADO);
            notifyAll();
        }
        atualizarTentativas(0);
        log.info("Conectado ao servidor");
        interfaceGrafica.execute(() -> aoConectar.forEach(Runnable::run));
    }

    /** 1 s, 2 s, 5 s, 5 s… contados desde a queda (ou desde a primeira tentativa, que é imediata). */
    private synchronized Duration proximoAtraso() {
        return ATRASOS.get(Math.min(atrasosUsados++, ATRASOS.size() - 1));
    }

    private void mudarEstado(EstadoConexao novo) {
        estadoAtual = novo;
        interfaceGrafica.execute(() -> estado.set(novo));
    }

    private void atualizarTentativas(int falhas) {
        interfaceGrafica.execute(() -> tentativasFalhas.set(falhas));
    }
}
