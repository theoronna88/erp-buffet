package com.suxberger.erp.hardware.balanca;

/** Uma leitura da balança (seção 12.1 do plano). */
public sealed interface LeituraPeso {

    /** Peso estável em gramas; zero quando o prato foi retirado. */
    record Estavel(int gramas) implements LeituraPeso {}

    record Instavel() implements LeituraPeso {}

    record Negativo() implements LeituraPeso {}

    record Sobrecarga() implements LeituraPeso {}

    /** Timeout ou quadro inválido: balança desligada, cabo solto. */
    record SemResposta() implements LeituraPeso {}
}
