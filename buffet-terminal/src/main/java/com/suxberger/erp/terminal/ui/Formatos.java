package com.suxberger.erp.terminal.ui;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Formatação para o operador: reais, quilos e hora de Brasília (seção 9.1 do plano). */
public final class Formatos {

    private static final Locale BRASIL = Locale.forLanguageTag("pt-BR");
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter HORA =
            DateTimeFormatter.ofPattern("HH:mm:ss").withZone(FUSO);
    private static final DateTimeFormatter DATA_HORA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(FUSO);

    private Formatos() {}

    public static String dinheiro(BigDecimal valor) {
        NumberFormat formato = NumberFormat.getCurrencyInstance(BRASIL);
        return formato.format(valor).replace(' ', ' ');
    }

    /** Valor digitado pelo operador ({@code "44,85"}, {@code "44.85"}, {@code "R$ 1.044,85"}). */
    public static BigDecimal lerValor(String texto) {
        String limpo =
                texto == null ? "" : texto.replace("R$", "").replace(" ", "").strip();
        if (limpo.contains(",")) {
            limpo = limpo.replace(".", "").replace(',', '.');
        }
        try {
            return new BigDecimal(limpo).setScale(2, java.math.RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Valor inválido: \"" + texto + "\".");
        }
    }

    /** Valor para o campo de digitação: {@code 44.85} → {@code "44,85"}. */
    public static String valorEditavel(BigDecimal valor) {
        return valor.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    /** {@code 520} → {@code "0,520 kg"}. */
    public static String peso(int gramas) {
        return String.format(BRASIL, "%.3f kg", gramas / 1000.0);
    }

    /** Quantidade de estoque com 3 casas: {@code 1.5, "kg"} → {@code "1,500 kg"}. */
    public static String quantidade(BigDecimal valor, String unidade) {
        return String.format(BRASIL, "%,.3f %s", valor, unidade);
    }

    /** Quantidade digitada ({@code "1,5"}, {@code "1.5"}), com 3 casas. */
    public static BigDecimal lerQuantidade(String texto) {
        String limpo = texto == null ? "" : texto.replace(" ", "").strip();
        if (limpo.contains(",")) {
            limpo = limpo.replace(".", "").replace(',', '.');
        }
        try {
            return new BigDecimal(limpo).setScale(3, java.math.RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Quantidade inválida: \"" + texto + "\".");
        }
    }

    /** Custo unitário com 4 casas: {@code 6.1234} → {@code "R$ 6,1234"}. */
    public static String custo(BigDecimal valor) {
        return "R$ " + String.format(BRASIL, "%,.4f", valor);
    }

    public static String hora(Instant instante) {
        return HORA.format(instante);
    }

    public static String dataHora(Instant instante) {
        return DATA_HORA.format(instante);
    }
}
