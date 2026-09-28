package com.suxberger.erp.hardware.balanca;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Interpreta a resposta da Urano ao {@code ENQ}. Função pura, separada do acesso à porta.
 *
 * <p>A Urano responde texto, sem {@code STX}/{@code ETX}, e o formato muda com o modelo e o protocolo escolhido na
 * balança (seguimos o que o ACBr aceita):
 *
 * <ul>
 *   <li>com rótulo: {@code " * PESO: 0,520kg"} (o {@code *} marca peso estável; sem ele, instável) ou
 *       {@code "PESO L: 0,520 kg"} (USE-CB2);
 *   <li>só o peso: {@code "  0,520kg"} (USE-P2).
 * </ul>
 *
 * Com vírgula ou ponto, o peso está em quilos; sem separador, em gramas. Sinal de menos indica peso negativo. A linha de
 * tara é ignorada. Pode vir no meio de sequências {@code ESC} de mostrador, que também são ignoradas.
 */
public final class RespostaUrano {

    private static final Pattern COM_ROTULO =
            Pattern.compile("PESO( L)?\\s*:\\s*(-?)\\s*(\\d+(?:[.,]\\d+)?)\\s*kg", Pattern.CASE_INSENSITIVE);
    private static final Pattern SO_PESO =
            Pattern.compile("(-?)\\s*(\\d+(?:[.,]\\d+)?)\\s*kg", Pattern.CASE_INSENSITIVE);

    private RespostaUrano() {}

    /** @return vazio se ainda não chegou um peso completo (terminado em {@code kg}) */
    public static Optional<LeituraPeso> interpretar(byte[] bytes, int tamanho) {
        String texto = new String(bytes, 0, tamanho, StandardCharsets.ISO_8859_1);

        MatchResult rotulo = ultimo(COM_ROTULO.matcher(texto));
        if (rotulo != null) {
            boolean semMarcaDeEstavel =
                    rotulo.group(1) == null && rotulo.start() >= 2 && texto.charAt(rotulo.start() - 2) == ' ';
            if (semMarcaDeEstavel) {
                return Optional.of(new LeituraPeso.Instavel());
            }
            return Optional.of(peso(rotulo.group(2), rotulo.group(3)));
        }
        if (texto.toUpperCase().contains("PESO") || texto.toUpperCase().contains("TARA")) {
            return Optional.empty();
        }
        MatchResult soPeso = ultimo(SO_PESO.matcher(texto));
        return soPeso == null ? Optional.empty() : Optional.of(peso(soPeso.group(1), soPeso.group(2)));
    }

    public static Optional<LeituraPeso> interpretar(byte[] bytes) {
        return interpretar(bytes, bytes.length);
    }

    private static MatchResult ultimo(Matcher matcher) {
        return matcher.results().reduce((primeiro, segundo) -> segundo).orElse(null);
    }

    private static LeituraPeso peso(String sinal, String numero) {
        if (!sinal.isEmpty()) {
            return new LeituraPeso.Negativo();
        }
        if (numero.contains(",") || numero.contains(".")) {
            BigDecimal quilos = new BigDecimal(numero.replace(',', '.'));
            return new LeituraPeso.Estavel(quilos.movePointRight(3).intValue());
        }
        return new LeituraPeso.Estavel(Integer.parseInt(numero));
    }
}
