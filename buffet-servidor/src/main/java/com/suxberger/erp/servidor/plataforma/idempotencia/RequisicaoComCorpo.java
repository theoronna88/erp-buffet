package com.suxberger.erp.servidor.plataforma.idempotencia;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Lê o corpo da requisição uma vez (para calcular o hash) e o entrega de novo a quem vier depois. */
class RequisicaoComCorpo extends HttpServletRequestWrapper {

    private final byte[] corpo;

    RequisicaoComCorpo(HttpServletRequest requisicao) throws IOException {
        super(requisicao);
        this.corpo = requisicao.getInputStream().readAllBytes();
    }

    byte[] corpo() {
        return corpo;
    }

    @Override
    public ServletInputStream getInputStream() {
        ByteArrayInputStream entrada = new ByteArrayInputStream(corpo);
        return new ServletInputStream() {
            @Override
            public int read() {
                return entrada.read();
            }

            @Override
            public int read(byte[] b, int off, int len) {
                return entrada.read(b, off, len);
            }

            @Override
            public boolean isFinished() {
                return entrada.available() == 0;
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setReadListener(ReadListener ouvinte) {
                throw new UnsupportedOperationException();
            }
        };
    }

    @Override
    public BufferedReader getReader() {
        return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
    }
}
