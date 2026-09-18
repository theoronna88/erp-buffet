package com.suxberger.erp.servidor.producao.interno;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Preparações de exemplo do perfil {@code dev}, com as fichas do dia de teste da Fase 5. Idempotente. */
@Component
@Profile("dev")
@Order(13)
class DadosDeExemploProducao implements ApplicationRunner {

    private static final String ARROZ = "f1";
    private static final String FEIJAO = "f2";
    private static final String OLEO = "f3";
    private static final String SAL = "f4";
    private static final String FRANGO = "f5";
    private static final String CEBOLA = "f6";
    private static final String ALHO = "f7";

    private final JdbcClient jdbc;

    DadosDeExemploProducao(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments argumentos) {
        if (preparacao("91", "Arroz branco", "2.5")) {
            item("91", ARROZ, "1");
            item("91", OLEO, "0.05");
            item("91", SAL, "0.02");
            item("91", ALHO, "0.01");
        }
        if (preparacao("92", "Feijão", "2.4")) {
            item("92", FEIJAO, "1");
            item("92", CEBOLA, "0.2");
            item("92", ALHO, "0.02");
            item("92", OLEO, "0.03");
            item("92", SAL, "0.02");
        }
        if (preparacao("93", "Frango assado", "2.4")) {
            item("93", FRANGO, "3");
            item("93", CEBOLA, "0.3");
            item("93", ALHO, "0.03");
            item("93", OLEO, "0.1");
            item("93", SAL, "0.03");
        }
    }

    private boolean preparacao(String sufixo, String nome, String rendimento) {
        return jdbc.sql("""
                                INSERT INTO producao_preparacao (id, nome, rendimento_kg, ativa, versao, criado_em,
                                    atualizado_em)
                                VALUES (:id, :nome, :rendimento, TRUE, 0, now(), now()) ON CONFLICT DO NOTHING
                                """)
                        .param("id", id(sufixo))
                        .param("nome", nome)
                        .param("rendimento", new BigDecimal(rendimento))
                        .update()
                == 1;
    }

    private void item(String preparacao, String insumo, String quantidade) {
        jdbc.sql("""
                        INSERT INTO producao_ficha_item (preparacao_id, insumo_id, quantidade)
                        VALUES (:preparacao, :insumo, :quantidade) ON CONFLICT DO NOTHING
                        """)
                .param("preparacao", id(preparacao))
                .param("insumo", id(insumo))
                .param("quantidade", new BigDecimal(quantidade))
                .update();
    }

    private static UUID id(String sufixo) {
        return UUID.fromString("01920000-0000-7000-8000-0000000000" + sufixo);
    }
}
