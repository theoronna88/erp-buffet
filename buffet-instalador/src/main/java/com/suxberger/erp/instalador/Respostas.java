package com.suxberger.erp.instalador;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * O que o técnico informa no assistente.
 *
 * @param porta em que os terminais se conectam ao servidor
 * @param senhaInstalacao exigida para parear terminais (fica com o técnico)
 * @param pinAdministrador PIN do primeiro operador (Gerente e Suporte), trocado depois pela gerência
 * @param licenca conteúdo do arquivo de licença emitido pela empresa (já conferido pelo assistente; vazio na
 *     atualização, que mantém a licença instalada)
 * @param horariosDeBackup horários diários do backup do banco
 * @param diasDeBackup por quantos dias os arquivos de backup ficam guardados
 */
public record Respostas(
        String restaurante,
        int porta,
        String senhaInstalacao,
        String pinAdministrador,
        String licenca,
        List<LocalTime> horariosDeBackup,
        int diasDeBackup) {

    public static final int PORTA_PADRAO = 8080;
    public static final List<LocalTime> BACKUP_PADRAO = List.of(LocalTime.of(15, 30), LocalTime.of(23, 30));

    /** O que impede a instalação, em mensagens para o técnico (vazia se estiver tudo certo). */
    public List<String> problemas() {
        List<String> problemas = new ArrayList<>();
        if (restaurante == null || restaurante.isBlank()) {
            problemas.add("Informe o nome do restaurante.");
        }
        if (porta < 1024 || porta > 65535) {
            problemas.add("A porta precisa estar entre 1024 e 65535.");
        }
        if (senhaInstalacao == null || senhaInstalacao.length() < 8) {
            problemas.add("A senha de instalação precisa de ao menos 8 caracteres.");
        } else if (senhaInstalacao.chars().anyMatch(Character::isWhitespace)) {
            problemas.add("A senha de instalação não pode ter espaços.");
        }
        if (pinAdministrador == null || !pinAdministrador.matches("\\d{4,6}")) {
            problemas.add("O PIN do Administrador precisa ter de 4 a 6 dígitos.");
        }
        if (licenca == null || licenca.isBlank()) {
            problemas.add("Escolha o arquivo de licença do restaurante.");
        }
        if (horariosDeBackup == null || horariosDeBackup.isEmpty()) {
            problemas.add("Escolha ao menos um horário de backup.");
        }
        if (diasDeBackup < 1) {
            problemas.add("Guarde os backups por ao menos 1 dia.");
        }
        return problemas;
    }
}
