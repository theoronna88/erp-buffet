package com.suxberger.erp.hardware.impressao;

import java.util.ArrayList;
import java.util.List;

/**
 * Documento de impressão num modelo neutro (seção 12.2 do plano): independente de ESC/POS, para permitir outras
 * saídas (arquivo, térmica, PDF).
 */
public record DocumentoImpressao(String titulo, List<Elemento> elementos) {

    public enum Alinhamento {
        ESQUERDA,
        CENTRO,
        DIREITA
    }

    public sealed interface Elemento {}

    /** @param grande altura e largura dobradas (títulos, total) */
    public record Texto(String conteudo, Alinhamento alinhamento, boolean negrito, boolean grande)
            implements Elemento {}

    /** Texto à esquerda e valor à direita na mesma linha (item e preço). */
    public record DuasColunas(String esquerda, String direita, boolean negrito) implements Elemento {}

    public record Separador() implements Elemento {}

    public record LinhaEmBranco() implements Elemento {}

    public record CodigoDeBarras(String conteudo) implements Elemento {}

    public record QrCode(String conteudo) implements Elemento {}

    public record Corte() implements Elemento {}

    public DocumentoImpressao {
        elementos = List.copyOf(elementos);
    }

    public static Construtor novo(String titulo) {
        return new Construtor(titulo);
    }

    public static final class Construtor {

        private final String titulo;
        private final List<Elemento> elementos = new ArrayList<>();

        private Construtor(String titulo) {
            this.titulo = titulo;
        }

        public Construtor texto(String conteudo) {
            elementos.add(new Texto(conteudo, Alinhamento.ESQUERDA, false, false));
            return this;
        }

        public Construtor centro(String conteudo) {
            elementos.add(new Texto(conteudo, Alinhamento.CENTRO, false, false));
            return this;
        }

        public Construtor destaque(String conteudo) {
            elementos.add(new Texto(conteudo, Alinhamento.CENTRO, true, true));
            return this;
        }

        public Construtor negrito(String conteudo) {
            elementos.add(new Texto(conteudo, Alinhamento.ESQUERDA, true, false));
            return this;
        }

        public Construtor colunas(String esquerda, String direita) {
            elementos.add(new DuasColunas(esquerda, direita, false));
            return this;
        }

        public Construtor colunasNegrito(String esquerda, String direita) {
            elementos.add(new DuasColunas(esquerda, direita, true));
            return this;
        }

        public Construtor separador() {
            elementos.add(new Separador());
            return this;
        }

        public Construtor linhaEmBranco() {
            elementos.add(new LinhaEmBranco());
            return this;
        }

        public Construtor codigoDeBarras(String conteudo) {
            elementos.add(new CodigoDeBarras(conteudo));
            return this;
        }

        public Construtor qrCode(String conteudo) {
            elementos.add(new QrCode(conteudo));
            return this;
        }

        public Construtor corte() {
            elementos.add(new Corte());
            return this;
        }

        public DocumentoImpressao construir() {
            return new DocumentoImpressao(titulo, elementos);
        }
    }
}
