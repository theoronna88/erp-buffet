package com.suxberger.erp.terminal.api;

/** Recebe os sinais de que o servidor está ou não respondendo, vindos de qualquer chamada ao servidor. */
public interface ObservadorDeConexao {

    ObservadorDeConexao NENHUM = new ObservadorDeConexao() {
        @Override
        public void servidorRespondeu() {}

        @Override
        public void servidorNaoRespondeu(Throwable causa) {}
    };

    void servidorRespondeu();

    void servidorNaoRespondeu(Throwable causa);
}
