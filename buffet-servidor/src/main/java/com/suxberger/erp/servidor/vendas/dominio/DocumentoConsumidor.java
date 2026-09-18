package com.suxberger.erp.servidor.vendas.dominio;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;

/** CPF ou CNPJ do consumidor ("CPF na nota"), só dígitos e com dígitos verificadores conferidos. */
public record DocumentoConsumidor(String digitos) {

    public DocumentoConsumidor {
        digitos = digitos == null ? "" : digitos.replaceAll("\\D", "");
        if (!(digitos.length() == 11 ? cpfValido(digitos) : digitos.length() == 14 && cnpjValido(digitos))) {
            throw new ErroNegocioException(
                    CodigoErro.DOCUMENTO_CONSUMIDOR_INVALIDO, "CPF ou CNPJ inválido. Confira os números.");
        }
    }

    static boolean cpfValido(String cpf) {
        if (cpf.chars().distinct().count() == 1) {
            return false;
        }
        return digito(cpf, 9, 10) == cpf.charAt(9) - '0' && digito(cpf, 10, 11) == cpf.charAt(10) - '0';
    }

    static boolean cnpjValido(String cnpj) {
        if (cnpj.chars().distinct().count() == 1) {
            return false;
        }
        int[] pesos1 = {5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};
        int[] pesos2 = {6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};
        return digitoCnpj(cnpj, pesos1) == cnpj.charAt(12) - '0' && digitoCnpj(cnpj, pesos2) == cnpj.charAt(13) - '0';
    }

    private static int digito(String numero, int tamanho, int pesoInicial) {
        int soma = 0;
        for (int i = 0; i < tamanho; i++) {
            soma += (numero.charAt(i) - '0') * (pesoInicial - i);
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }

    private static int digitoCnpj(String cnpj, int[] pesos) {
        int soma = 0;
        for (int i = 0; i < pesos.length; i++) {
            soma += (cnpj.charAt(i) - '0') * pesos[i];
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }
}
