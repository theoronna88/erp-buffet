package com.suxberger.erp.terminal.ui;

/** Retorno sonoro ao operador (seção 11.4 do plano); o visual fica nas telas. */
public interface Sinalizador {

    Sinalizador SILENCIOSO = new Sinalizador() {
        @Override
        public void sucesso() {}

        @Override
        public void erro() {}
    };

    void sucesso();

    void erro();

    /**
     * Bipe do sistema operacional: um no sucesso, dois no erro. Só no Windows (os terminais de produção): em outros
     * sistemas, iniciar o AWT junto com o JavaFX pode travar a interface, e fica só o retorno visual.
     */
    static Sinalizador doSistema() {
        if (!System.getProperty("os.name", "").startsWith("Windows")) {
            return SILENCIOSO;
        }
        return new Sinalizador() {
            @Override
            public void sucesso() {
                bipar(1);
            }

            @Override
            public void erro() {
                bipar(2);
            }

            private void bipar(int vezes) {
                Thread.ofVirtual().start(() -> {
                    try {
                        for (int i = 0; i < vezes; i++) {
                            java.awt.Toolkit.getDefaultToolkit().beep();
                            Thread.sleep(150);
                        }
                    } catch (Throwable ignorado) {
                        // Sem som disponível: fica só o retorno visual.
                    }
                });
            }
        };
    }
}
