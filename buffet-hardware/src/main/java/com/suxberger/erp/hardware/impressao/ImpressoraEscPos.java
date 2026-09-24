package com.suxberger.erp.hardware.impressao;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Térmica ESC/POS real: monta os bytes com {@link ComandosEscPos} e os envia pelo meio da subclasse (rede ou porta
 * serial). Uma impressão por vez em cada destino, mesmo quando o comprovante e a gaveta usam objetos diferentes para
 * a mesma impressora.
 */
public abstract class ImpressoraEscPos implements Impressora {

    private static final Logger log = LoggerFactory.getLogger(ImpressoraEscPos.class);
    private static final ConcurrentHashMap<String, ReentrantLock> TRAVAS = new ConcurrentHashMap<>();

    protected final String nome;
    private final int colunas;
    private final boolean cortarPapel;

    protected ImpressoraEscPos(String nome, int colunas, boolean cortarPapel) {
        this.nome = nome;
        this.colunas = colunas;
        this.cortarPapel = cortarPapel;
    }

    @Override
    public void imprimir(DocumentoImpressao documento) {
        enviarUmPorVez(ComandosEscPos.documento(documento, colunas, cortarPapel));
        log.info("Impresso em \"{}\" ({}): {}", nome, destino(), documento.titulo());
    }

    @Override
    public void abrirGaveta() {
        enviarUmPorVez(ComandosEscPos.abrirGaveta());
        log.info("Gaveta aberta em \"{}\" ({})", nome, destino());
    }

    /** Endereço ou porta da impressora, para as mensagens e para a trava. */
    protected abstract String destino();

    /** Envia os bytes; falhas viram {@link com.suxberger.erp.hardware.ErroDeHardware} com a mensagem ao operador. */
    protected abstract void enviar(byte[] bytes);

    private void enviarUmPorVez(byte[] bytes) {
        ReentrantLock trava = TRAVAS.computeIfAbsent(destino(), d -> new ReentrantLock());
        trava.lock();
        try {
            enviar(bytes);
        } finally {
            trava.unlock();
        }
    }
}
