package com.suxberger.erp.terminal;

import java.util.Optional;

/** Versão do aplicativo, lida do manifesto do jar ({@code dev} ao rodar pelo Maven). */
public final class VersaoApp {

    private VersaoApp() {}

    public static String atual() {
        return Optional.ofNullable(VersaoApp.class.getPackage().getImplementationVersion())
                .orElse("dev");
    }
}
