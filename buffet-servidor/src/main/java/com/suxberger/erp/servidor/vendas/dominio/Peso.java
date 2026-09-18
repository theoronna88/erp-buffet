package com.suxberger.erp.servidor.vendas.dominio;

/** Peso em gramas inteiros (seção 9.2 do plano): a balança já entrega gramas. */
public record Peso(int gramas) implements Comparable<Peso> {

    public Peso {
        if (gramas < 0) {
            throw new IllegalArgumentException("Peso negativo");
        }
    }

    public boolean menorQue(Peso outro) {
        return gramas < outro.gramas;
    }

    @Override
    public int compareTo(Peso outro) {
        return Integer.compare(gramas, outro.gramas);
    }

    @Override
    public String toString() {
        return gramas + " g";
    }
}
