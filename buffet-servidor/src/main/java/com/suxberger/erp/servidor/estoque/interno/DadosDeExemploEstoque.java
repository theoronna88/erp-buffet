package com.suxberger.erp.servidor.estoque.interno;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Insumos de exemplo do perfil {@code dev}, com uma entrada cada: os mesmos do dia de teste da Fase 5
 * ({@code docs/aceite/fase5-dia-de-teste.csv}). Idempotente.
 */
@Component
@Profile("dev")
@Order(12)
class DadosDeExemploEstoque implements ApplicationRunner {

    private final JdbcClient jdbc;

    DadosDeExemploEstoque(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments argumentos) {
        insumo("f1", "Arroz", "KG", "5", "20", "120.00");
        insumo("f2", "Feijão", "KG", "3", "10", "85.00");
        insumo("f3", "Óleo", "L", "2", "9", "72.00");
        insumo("f4", "Sal", "KG", "0.5", "1", "2.00");
        insumo("f5", "Frango", "KG", "5", "15", "187.50");
        insumo("f6", "Cebola", "KG", "1", "5", "22.50");
        insumo("f7", "Alho", "KG", "0.2", "1", "30.00");
    }

    private void insumo(String sufixo, String nome, String unidade, String minimo, String quantidade, String valor) {
        UUID id = UUID.fromString("01920000-0000-7000-8000-0000000000" + sufixo);
        BigDecimal qtd = new BigDecimal(quantidade);
        BigDecimal custo = new BigDecimal(valor).divide(qtd, 4, RoundingMode.HALF_UP);
        int criados = jdbc.sql("""
                        INSERT INTO estoque_insumo (id, nome, unidade, estoque_minimo, saldo, custo_medio, ativo, versao,
                            criado_em, atualizado_em)
                        VALUES (:id, :nome, :unidade, :minimo, :saldo, :custo, TRUE, 0, now(), now())
                        ON CONFLICT DO NOTHING
                        """)
                .param("id", id)
                .param("nome", nome)
                .param("unidade", unidade)
                .param("minimo", new BigDecimal(minimo))
                .param("saldo", qtd)
                .param("custo", custo)
                .update();
        if (criados == 1) {
            jdbc.sql("""
                            INSERT INTO estoque_movimento (id, insumo_id, tipo, quantidade, valor, saldo_apos,
                                custo_medio_apos, descricao, registrado_em)
                            VALUES (gen_random_uuid(), :id, 'ENTRADA', :quantidade, :valor, :quantidade, :custo,
                                'Entrada — dados de exemplo', now())
                            """)
                    .param("id", id)
                    .param("quantidade", qtd)
                    .param("valor", new BigDecimal(valor))
                    .param("custo", custo)
                    .update();
        }
    }
}
