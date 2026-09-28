package com.suxberger.erp.terminal.hardware;

import com.suxberger.erp.contrato.acesso.ConfiguracaoDoTerminal;
import com.suxberger.erp.contrato.hardware.ConfiguracaoBalanca;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.ModoImpressao;
import com.suxberger.erp.contrato.hardware.TipoBalanca;
import com.suxberger.erp.hardware.balanca.Balanca;
import com.suxberger.erp.hardware.balanca.LeituraPeso;
import com.suxberger.erp.hardware.impressao.ImpressoraA4;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Cria, troca e encerra os dispositivos do terminal conforme a configuração vinda do servidor, a quente (seção 11.6
 * do plano): só o que mudou é recriado, sem reiniciar o aplicativo nem derrubar a tela. Falha num dispositivo vira
 * estado de erro e não impede os outros nem o aplicativo.
 *
 * <p>As leituras da balança são repassadas aos ouvintes (a tela de pesagem), que continuam os mesmos mesmo quando a
 * balança é trocada.
 */
public class GerenciadorHardware implements AutoCloseable {

    /** Uso de cada impressora no terminal (decisão D19). */
    public enum Finalidade {
        COMPROVANTE,
        TICKET_PESAGEM,
        GAVETA
    }

    private static final Logger log = LoggerFactory.getLogger(GerenciadorHardware.class);

    private record Chave(Impressora cadastrada, ModoImpressao modo) {}

    private final FabricaDeDispositivos fabrica;
    private final CopyOnWriteArrayList<Consumer<LeituraPeso>> ouvintesDaBalanca = new CopyOnWriteArrayList<>();
    private final CopyOnWriteArrayList<Runnable> aoMudar = new CopyOnWriteArrayList<>();

    private ConfiguracaoBalanca configuracaoDaBalanca;
    private Balanca balanca;
    private EstadoDispositivo estadoDaBalanca = EstadoDispositivo.naoConfigurado();
    private final Map<Finalidade, Chave> chaves = new EnumMap<>(Finalidade.class);
    private final Map<Finalidade, com.suxberger.erp.hardware.impressao.Impressora> termicas =
            new EnumMap<>(Finalidade.class);
    private final Map<Finalidade, EstadoDispositivo> estados = new EnumMap<>(Finalidade.class);
    private Chave chaveA4;
    private ImpressoraA4 a4;
    private EstadoDispositivo estadoDaA4 = EstadoDispositivo.naoConfigurado();

    public GerenciadorHardware(FabricaDeDispositivos fabrica) {
        this.fabrica = fabrica;
        for (Finalidade finalidade : Finalidade.values()) {
            estados.put(finalidade, EstadoDispositivo.naoConfigurado());
        }
    }

    /** Aplica a configuração recebida do servidor. Bloqueante (pode abrir portas): fora da thread da interface. */
    public synchronized void aplicar(ConfiguracaoDoTerminal configuracao) {
        aplicarBalanca(configuracao.configuracao().balanca());
        var impressao = configuracao.configuracao().impressao();
        aplicarTermica(Finalidade.COMPROVANTE, impressao.comprovante(), configuracao);
        aplicarTermica(Finalidade.TICKET_PESAGEM, impressao.ticketPesagem(), configuracao);
        aplicarTermica(Finalidade.GAVETA, configuracao.configuracao().gaveta().impressoraId(), configuracao);
        aplicarA4(impressao.documentoA4(), configuracao);
        log.info(
                "Hardware aplicado: balança={}, comprovante={}, ticket={}, gaveta={}, A4={}",
                estadoDaBalanca.descricao(),
                estados.get(Finalidade.COMPROVANTE).descricao(),
                estados.get(Finalidade.TICKET_PESAGEM).descricao(),
                estados.get(Finalidade.GAVETA).descricao(),
                estadoDaA4.descricao());
        aoMudar.forEach(Runnable::run);
    }

    /** Ouvinte das leituras da balança; permanece ao trocar de balança. Devolve a ação que o remove. */
    public Runnable ouvirBalanca(Consumer<LeituraPeso> ouvinte) {
        ouvintesDaBalanca.add(ouvinte);
        return () -> ouvintesDaBalanca.remove(ouvinte);
    }

    /** Chamado (fora da thread da interface) depois de cada configuração aplicada. Devolve a ação que o remove. */
    public Runnable aoMudar(Runnable ouvinte) {
        aoMudar.add(ouvinte);
        return () -> aoMudar.remove(ouvinte);
    }

    public synchronized EstadoDispositivo estadoDaBalanca() {
        return estadoDaBalanca;
    }

    public synchronized EstadoDispositivo estado(Finalidade finalidade) {
        return estados.get(finalidade);
    }

    public synchronized EstadoDispositivo estadoDaA4() {
        return estadoDaA4;
    }

    public synchronized Optional<ConfiguracaoBalanca> configuracaoDaBalanca() {
        return Optional.ofNullable(balanca == null ? null : configuracaoDaBalanca);
    }

    public synchronized Optional<com.suxberger.erp.hardware.impressao.Impressora> impressora(Finalidade finalidade) {
        return Optional.ofNullable(termicas.get(finalidade));
    }

    public synchronized Optional<ImpressoraA4> impressoraA4() {
        return Optional.ofNullable(a4);
    }

    @Override
    public synchronized void close() {
        pararBalanca();
    }

    private void aplicarBalanca(ConfiguracaoBalanca nova) {
        if (Objects.equals(nova, configuracaoDaBalanca)) {
            return;
        }
        pararBalanca();
        configuracaoDaBalanca = nova;
        if (nova.tipo() == TipoBalanca.NENHUMA) {
            estadoDaBalanca = EstadoDispositivo.naoConfigurado();
            return;
        }
        try {
            balanca = fabrica.balanca(nova);
            balanca.iniciar(leitura -> ouvintesDaBalanca.forEach(o -> o.accept(leitura)));
            estadoDaBalanca = EstadoDispositivo.pronto(descricao(nova));
        } catch (RuntimeException e) {
            log.warn("Balança não iniciou: {}", e.getMessage());
            balanca = null;
            estadoDaBalanca = EstadoDispositivo.erro(e.getMessage());
        }
    }

    private void pararBalanca() {
        if (balanca != null) {
            try {
                balanca.parar();
            } catch (RuntimeException e) {
                log.debug("Falha ao parar a balança", e);
            }
            balanca = null;
        }
    }

    private void aplicarTermica(Finalidade finalidade, UUID id, ConfiguracaoDoTerminal configuracao) {
        Chave nova = cadastrada(id, configuracao)
                .map(i -> new Chave(i, configuracao.modoImpressao()))
                .orElse(null);
        if (Objects.equals(nova, chaves.get(finalidade))) {
            return;
        }
        chaves.put(finalidade, nova);
        termicas.remove(finalidade);
        if (nova == null) {
            estados.put(finalidade, EstadoDispositivo.naoConfigurado());
            return;
        }
        try {
            termicas.put(finalidade, fabrica.termica(nova.cadastrada(), nova.modo()));
            estados.put(finalidade, EstadoDispositivo.pronto(descricao(nova)));
        } catch (RuntimeException e) {
            log.warn("Impressora {} não iniciou: {}", nova.cadastrada().nome(), e.getMessage());
            estados.put(finalidade, EstadoDispositivo.erro(e.getMessage()));
        }
    }

    private void aplicarA4(UUID id, ConfiguracaoDoTerminal configuracao) {
        Chave nova = cadastrada(id, configuracao)
                .map(i -> new Chave(i, configuracao.modoImpressao()))
                .orElse(null);
        if (Objects.equals(nova, chaveA4)) {
            return;
        }
        chaveA4 = nova;
        a4 = null;
        if (nova == null) {
            estadoDaA4 = EstadoDispositivo.naoConfigurado();
            return;
        }
        try {
            a4 = fabrica.a4(nova.cadastrada(), nova.modo());
            estadoDaA4 = EstadoDispositivo.pronto(descricao(nova));
        } catch (RuntimeException e) {
            estadoDaA4 = EstadoDispositivo.erro(e.getMessage());
        }
    }

    private static Optional<Impressora> cadastrada(UUID id, ConfiguracaoDoTerminal configuracao) {
        return Optional.ofNullable(id)
                .flatMap(i -> configuracao.impressoras().stream()
                        .filter(p -> p.id().equals(i))
                        .findFirst());
    }

    private static String descricao(ConfiguracaoBalanca balanca) {
        return switch (balanca.tipo()) {
            case SIMULADA -> "Balança simulada";
            case TOLEDO_PRT1 -> "Toledo Prt1 em " + balanca.porta();
            case URANO -> "Urano em " + balanca.porta();
            case NENHUMA -> "Nenhuma";
        };
    }

    private static String descricao(Chave chave) {
        return chave.cadastrada().nome() + (chave.modo() == ModoImpressao.SIMULADA ? " (simulada)" : "");
    }
}
