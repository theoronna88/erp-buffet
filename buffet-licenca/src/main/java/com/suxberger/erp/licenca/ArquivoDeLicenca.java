package com.suxberger.erp.licenca;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.time.LocalDate;
import java.util.Base64;
import java.util.Properties;
import java.util.UUID;

/**
 * Arquivo de licença: uma linha {@code <dados>.<assinatura>}, os dois em Base64 URL. A assinatura Ed25519 cobre os
 * bytes exatos dos dados; qualquer alteração (terminais, validade) invalida o arquivo.
 */
public final class ArquivoDeLicenca {

    private static final Base64.Encoder CODIFICAR = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODIFICAR = Base64.getUrlDecoder();

    private ArquivoDeLicenca() {}

    public static String emitir(Licenca licenca, PrivateKey chavePrivada) {
        Properties dados = new Properties();
        dados.setProperty("versao", "1");
        dados.setProperty("id", licenca.id().toString());
        dados.setProperty("restaurante", licenca.restaurante());
        dados.setProperty("terminais", String.valueOf(licenca.terminais()));
        dados.setProperty("validaAte", licenca.validaAte().toString());
        dados.setProperty("carenciaDias", String.valueOf(licenca.carenciaDias()));
        dados.setProperty("emitidaEm", licenca.emitidaEm().toString());
        StringWriter texto = new StringWriter();
        try {
            dados.store(texto, "Licença ERP Buffet");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        byte[] bytes = texto.toString().getBytes(StandardCharsets.UTF_8);
        try {
            Signature assinatura = Signature.getInstance("Ed25519");
            assinatura.initSign(chavePrivada);
            assinatura.update(bytes);
            return CODIFICAR.encodeToString(bytes) + "." + CODIFICAR.encodeToString(assinatura.sign());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Não foi possível assinar a licença: " + e.getMessage(), e);
        }
    }

    /**
     * Confere a assinatura e lê a licença.
     *
     * @throws LicencaInvalida arquivo corrompido, alterado ou assinado por outra chave
     */
    public static Licenca ler(String conteudo, PublicKey chavePublica) {
        String limpo = conteudo == null ? "" : conteudo.strip();
        int ponto = limpo.indexOf('.');
        if (ponto <= 0 || ponto == limpo.length() - 1) {
            throw new LicencaInvalida("O arquivo não é uma licença do ERP Buffet.");
        }
        byte[] dados;
        byte[] assinado;
        try {
            dados = DECODIFICAR.decode(limpo.substring(0, ponto));
            assinado = DECODIFICAR.decode(limpo.substring(ponto + 1));
        } catch (IllegalArgumentException e) {
            throw new LicencaInvalida("O arquivo de licença está corrompido.");
        }
        try {
            Signature assinatura = Signature.getInstance("Ed25519");
            assinatura.initVerify(chavePublica);
            assinatura.update(dados);
            if (!assinatura.verify(assinado)) {
                throw new LicencaInvalida(
                        "A assinatura da licença não confere: o arquivo foi alterado ou não é da empresa.");
            }
        } catch (GeneralSecurityException e) {
            throw new LicencaInvalida("A assinatura da licença não confere: " + e.getMessage());
        }
        Properties propriedades = new Properties();
        try {
            propriedades.load(new StringReader(new String(dados, StandardCharsets.UTF_8)));
            return new Licenca(
                    UUID.fromString(propriedades.getProperty("id")),
                    propriedades.getProperty("restaurante"),
                    Integer.parseInt(propriedades.getProperty("terminais")),
                    LocalDate.parse(propriedades.getProperty("validaAte")),
                    Integer.parseInt(propriedades.getProperty("carenciaDias")),
                    LocalDate.parse(propriedades.getProperty("emitidaEm")));
        } catch (IOException | RuntimeException e) {
            throw new LicencaInvalida("A licença tem dados inválidos: " + e.getMessage());
        }
    }
}
