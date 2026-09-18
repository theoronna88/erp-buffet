package com.suxberger.erp.terminal.telas.terminais;

import com.suxberger.erp.contrato.acesso.Terminal;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.SalvarImpressora;
import com.suxberger.erp.contrato.hardware.TipoImpressora;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/** Campos do cadastro de impressora; os exigidos dependem do tipo (decisão D19). */
public class FormularioDeImpressora {

    public final StringProperty nome = new SimpleStringProperty("");
    public final ObjectProperty<TipoImpressora> tipo = new SimpleObjectProperty<>(TipoImpressora.TERMICA_REDE);
    public final BooleanProperty ativa = new SimpleBooleanProperty(true);
    public final StringProperty ip = new SimpleStringProperty("");
    public final StringProperty porta = new SimpleStringProperty("9100");
    public final ObjectProperty<Terminal> terminal = new SimpleObjectProperty<>();
    public final StringProperty portaSerial = new SimpleStringProperty("");
    public final StringProperty baud = new SimpleStringProperty("9600");
    public final StringProperty colunas = new SimpleStringProperty("48");
    public final BooleanProperty cortarPapel = new SimpleBooleanProperty(true);
    public final BooleanProperty temGaveta = new SimpleBooleanProperty(false);

    private Optional<UUID> id = Optional.empty();

    public Optional<UUID> id() {
        return id;
    }

    public void carregar(Impressora impressora, List<Terminal> terminais) {
        id = Optional.of(impressora.id());
        nome.set(impressora.nome());
        tipo.set(impressora.tipo());
        ativa.set(impressora.ativa());
        ip.set(Optional.ofNullable(impressora.ip()).orElse(""));
        porta.set(impressora.porta() == null ? "9100" : String.valueOf(impressora.porta()));
        terminal.set(terminais.stream()
                .filter(t -> t.id().equals(impressora.terminalId()))
                .findFirst()
                .orElse(null));
        portaSerial.set(Optional.ofNullable(impressora.portaSerial()).orElse(""));
        baud.set(impressora.baud() == null ? "9600" : String.valueOf(impressora.baud()));
        colunas.set(String.valueOf(impressora.colunas()));
        cortarPapel.set(impressora.cortarPapel());
        temGaveta.set(impressora.temGaveta());
    }

    /** @throws IllegalArgumentException com a mensagem ao operador, se algum número for inválido */
    public SalvarImpressora paraSalvar() {
        boolean serial = tipo.get() == TipoImpressora.TERMICA_SERIAL;
        return new SalvarImpressora(
                nome.get().strip(),
                tipo.get(),
                ativa.get(),
                serial ? null : ip.get().strip(),
                tipo.get() == TipoImpressora.TERMICA_REDE ? inteiro(porta.get(), "porta") : null,
                serial && terminal.get() != null ? terminal.get().id() : null,
                serial ? portaSerial.get().strip() : null,
                serial ? inteiro(baud.get(), "velocidade") : null,
                inteiro(colunas.get(), "colunas"),
                cortarPapel.get(),
                temGaveta.get());
    }

    private static int inteiro(String texto, String campo) {
        try {
            return Integer.parseInt(texto.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Número inválido em " + campo + ".");
        }
    }
}
