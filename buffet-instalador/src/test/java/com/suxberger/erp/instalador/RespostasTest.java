package com.suxberger.erp.instalador;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class RespostasTest {

    @Test
    void respostasValidas() {
        assertThat(new Respostas("Buffet da Ana", 8080, "segredo123", "1234", "licenca", Respostas.BACKUP_PADRAO, 30)
                        .problemas())
                .isEmpty();
    }

    @Test
    void explicaCadaProblema() {
        assertThat(new Respostas(" ", 80, "curta", "12a", "", List.of(), 0).problemas())
                .containsExactly(
                        "Informe o nome do restaurante.",
                        "A porta precisa estar entre 1024 e 65535.",
                        "A senha de instalação precisa de ao menos 8 caracteres.",
                        "O PIN do Administrador precisa ter de 4 a 6 dígitos.",
                        "Escolha o arquivo de licença do restaurante.",
                        "Escolha ao menos um horário de backup.",
                        "Guarde os backups por ao menos 1 dia.");
        assertThat(new Respostas("X", 8080, "com espaco", "1234", "licenca", Respostas.BACKUP_PADRAO, 1).problemas())
                .containsExactly("A senha de instalação não pode ter espaços.");
    }

    @Test
    void senhasGeradasSaoAlfanumericasEDiferentes() {
        String a = Senhas.gerar(24);
        assertThat(a).hasSize(24).matches("[A-Za-z0-9]+").isNotEqualTo(Senhas.gerar(24));
    }
}
