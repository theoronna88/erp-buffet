package com.suxberger.erp.licenca;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.KeyPair;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Ferramenta da empresa (não vai para o cliente):
 *
 * <pre>
 * chaves  --pasta=DIR                                   gera o par de chaves (uma vez só)
 * emitir  --chave=PRIVADA --restaurante=NOME --terminais=N --valida-ate=AAAA-MM-DD
 *         [--carencia=DIAS] --saida=ARQUIVO.lic           emite e assina uma licença
 * ver     ARQUIVO.lic [--chave-publica=ARQUIVO]         confere e mostra uma licença
 * </pre>
 */
public final class FerramentaDeLicenca {

    private FerramentaDeLicenca() {}

    public static void main(String[] argumentos) throws IOException {
        if (argumentos.length == 0 || argumentos[0].equals("ajuda")) {
            ajuda();
            return;
        }
        Map<String, String> opcoes = opcoes(argumentos);
        switch (argumentos[0]) {
            case "chaves" -> chaves(Path.of(exigir(opcoes, "pasta")));
            case "emitir" -> emitir(opcoes);
            case "ver" -> ver(argumentos.length > 1 ? Path.of(argumentos[1]) : null, opcoes);
            default -> {
                System.err.println("Comando desconhecido: " + argumentos[0]);
                ajuda();
                System.exit(2);
            }
        }
    }

    static void chaves(Path pasta) throws IOException {
        Path privada = pasta.resolve("licenca-chave-privada.txt");
        if (Files.exists(privada)) {
            throw new IllegalStateException("Já existe uma chave privada em " + privada + ": não sobrescrevo.");
        }
        Files.createDirectories(pasta);
        KeyPair par = Chaves.gerarPar();
        Files.writeString(privada, """
                # Chave PRIVADA de licenças do ERP Buffet. Guarde com cuidado e faça cópia segura:
                # quem tem este arquivo emite licenças; sem ele, não é possível renovar licenças.
                # NUNCA coloque no repositório.
                %s
                """.formatted(Chaves.base64(par.getPrivate())));
        try {
            Files.setPosixFilePermissions(privada, PosixFilePermissions.fromString("rw-------"));
        } catch (UnsupportedOperationException e) {
            // Windows: permissões pelo Explorer
        }
        Path publica = pasta.resolve("chave-publica.txt");
        Files.writeString(
                publica,
                "# Chave pública de licenças do ERP Buffet (vai dentro do programa).\n" + Chaves.base64(par.getPublic())
                        + "\n");
        System.out.println("Chave privada: " + privada);
        System.out.println("Chave pública: " + publica
                + " (copie para buffet-licenca/src/main/resources/com/suxberger/erp/licenca/chave-publica.txt)");
    }

    static void emitir(Map<String, String> opcoes) throws IOException {
        Licenca licenca = new Licenca(
                UUID.randomUUID(),
                exigir(opcoes, "restaurante"),
                Integer.parseInt(exigir(opcoes, "terminais")),
                LocalDate.parse(exigir(opcoes, "valida-ate")),
                Integer.parseInt(opcoes.getOrDefault("carencia", "0")),
                LocalDate.now());
        String conteudo =
                ArquivoDeLicenca.emitir(licenca, Chaves.privada(Files.readString(Path.of(exigir(opcoes, "chave")))));
        Path saida = Path.of(exigir(opcoes, "saida"));
        Files.writeString(saida, conteudo + "\n");
        System.out.println("Licença emitida em " + saida);
        mostrar(licenca);
    }

    static void ver(Path arquivo, Map<String, String> opcoes) throws IOException {
        if (arquivo == null) {
            throw new IllegalArgumentException("Informe o arquivo da licença.");
        }
        var chave = opcoes.containsKey("chave-publica")
                ? Chaves.publica(Files.readString(Path.of(opcoes.get("chave-publica"))))
                : Chaves.publicaDaEmpresa();
        mostrar(ArquivoDeLicenca.ler(Files.readString(arquivo), chave));
    }

    private static void mostrar(Licenca licenca) {
        System.out.println("  Restaurante: " + licenca.restaurante());
        System.out.println("  Terminais:   " + (licenca.terminais() == 0 ? "sem limite" : licenca.terminais()));
        System.out.println("  Válida até:  " + licenca.validaAte() + " (carência de " + licenca.carenciaDias()
                + " dias; bloqueia em " + licenca.bloqueadaEm() + ")");
        System.out.println("  Situação hoje: " + licenca.situacao(LocalDate.now()));
    }

    private static Map<String, String> opcoes(String[] argumentos) {
        Map<String, String> opcoes = new HashMap<>();
        for (String argumento : argumentos) {
            if (argumento.startsWith("--") && argumento.contains("=")) {
                opcoes.put(
                        argumento.substring(2, argumento.indexOf('=')),
                        argumento.substring(argumento.indexOf('=') + 1));
            }
        }
        return opcoes;
    }

    private static String exigir(Map<String, String> opcoes, String nome) {
        String valor = opcoes.get(nome);
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("Falta --" + nome + "=...");
        }
        return valor;
    }

    private static void ajuda() {
        System.out.println("""
                Ferramenta de licenças do ERP Buffet (uso interno da empresa)
                  chaves  --pasta=DIR
                  emitir  --chave=PRIVADA --restaurante=NOME --terminais=N --valida-ate=AAAA-MM-DD [--carencia=DIAS] --saida=ARQUIVO.lic
                  ver     ARQUIVO.lic [--chave-publica=ARQUIVO]""");
    }
}
