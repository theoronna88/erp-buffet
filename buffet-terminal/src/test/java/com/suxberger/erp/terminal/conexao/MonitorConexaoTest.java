package com.suxberger.erp.terminal.conexao;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MonitorConexaoTest {

    /** Agendador controlado pelo teste: guarda as tarefas e os atrasos pedidos. */
    static class AgendadorManual implements Agendador {
        final Deque<Runnable> pendentes = new ArrayDeque<>();
        final List<Duration> atrasos = new ArrayList<>();

        @Override
        public void agendar(Runnable tarefa, Duration atraso) {
            pendentes.add(tarefa);
            atrasos.add(atraso);
        }

        void executarProxima() {
            pendentes.removeFirst().run();
        }
    }

    static class ConectorFalso implements Conector {
        boolean servidorNoAr;
        boolean recusado;
        int desconexoes;

        @Override
        public void conectar() {
            if (recusado) {
                throw new ConexaoRecusadaException("revogado", null);
            }
            if (!servidorNoAr) {
                throw new IllegalStateException("recusado");
            }
        }

        @Override
        public void desconectar() {
            desconexoes++;
        }
    }

    private final AgendadorManual agendador = new AgendadorManual();
    private final ConectorFalso conector = new ConectorFalso();
    private final MonitorConexao monitor = new MonitorConexao(agendador, Runnable::run);
    private int recargas;

    @BeforeEach
    void preparar() {
        monitor.definirConector(conector);
        monitor.aoConectar(() -> recargas++);
    }

    @Test
    void comecaConectandoEConectaNaPrimeiraTentativa() {
        conector.servidorNoAr = true;
        assertThat(monitor.estadoProperty().get()).isEqualTo(EstadoConexao.CONECTANDO);

        monitor.iniciar();
        agendador.executarProxima();

        assertThat(agendador.atrasos).containsExactly(Duration.ZERO);
        assertThat(monitor.estadoProperty().get()).isEqualTo(EstadoConexao.CONECTADO);
        assertThat(recargas).isEqualTo(1);
    }

    @Test
    void tentaDeNovoComIntervaloCrescenteAte5Segundos() {
        monitor.iniciar();
        for (int i = 0; i < 5; i++) {
            agendador.executarProxima();
        }

        assertThat(agendador.atrasos)
                .containsExactly(
                        Duration.ZERO,
                        Duration.ofSeconds(1),
                        Duration.ofSeconds(2),
                        Duration.ofSeconds(5),
                        Duration.ofSeconds(5),
                        Duration.ofSeconds(5));
        assertThat(monitor.tentativasFalhasProperty().get()).isEqualTo(5);
        assertThat(monitor.estadoProperty().get()).isEqualTo(EstadoConexao.CONECTANDO);
    }

    @Test
    void quedaBloqueiaEReconexaoRecarregaATela() {
        conectarDeInicio();

        conector.servidorNoAr = false;
        monitor.perdeuConexao(new RuntimeException("cabo"));

        assertThat(monitor.estadoProperty().get()).isEqualTo(EstadoConexao.RECONECTANDO);
        assertThat(conector.desconexoes).isEqualTo(1);
        agendador.executarProxima();
        agendador.executarProxima();
        agendador.executarProxima();
        assertThat(agendador.atrasos.subList(1, agendador.atrasos.size()))
                .as("intervalos depois da queda")
                .containsExactly(
                        Duration.ofSeconds(1), Duration.ofSeconds(2), Duration.ofSeconds(5), Duration.ofSeconds(5));
        assertThat(monitor.tentativasFalhasProperty().get()).isEqualTo(3);

        conector.servidorNoAr = true;
        agendador.executarProxima();

        assertThat(monitor.estadoProperty().get()).isEqualTo(EstadoConexao.CONECTADO);
        assertThat(monitor.tentativasFalhasProperty().get()).isZero();
        assertThat(recargas).as("recarregou depois de reconectar").isEqualTo(2);
    }

    @Test
    void variasFalhasAoMesmoTempoAgendamUmaSoTentativa() {
        conectarDeInicio();
        conector.servidorNoAr = false;

        monitor.perdeuConexao(new RuntimeException("rest"));
        monitor.perdeuConexao(new RuntimeException("ws"));
        monitor.servidorNaoRespondeu(new RuntimeException("rest de novo"));

        assertThat(agendador.pendentes).hasSize(1);
        assertThat(conector.desconexoes).isEqualTo(1);
    }

    @Test
    void falhaAntesDeConectarNaoAgendaTentativaExtra() {
        monitor.iniciar();

        monitor.perdeuConexao(new RuntimeException("rest"));

        assertThat(agendador.pendentes).hasSize(1);
    }

    @Test
    void terminalRecusadoParaDeTentarEAvisa() {
        List<String> recusas = new ArrayList<>();
        monitor.aoRecusar(() -> recusas.add("recusado"));
        conector.recusado = true;

        monitor.iniciar();
        agendador.executarProxima();

        assertThat(recusas).containsExactly("recusado");
        assertThat(agendador.pendentes).isEmpty();
    }

    private void conectarDeInicio() {
        conector.servidorNoAr = true;
        monitor.iniciar();
        agendador.executarProxima();
        assertThat(monitor.estadoProperty().get()).isEqualTo(EstadoConexao.CONECTADO);
    }
}
