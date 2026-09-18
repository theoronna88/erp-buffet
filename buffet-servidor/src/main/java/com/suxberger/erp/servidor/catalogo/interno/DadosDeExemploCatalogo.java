package com.suxberger.erp.servidor.catalogo.interno;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Catálogo de exemplo do perfil {@code dev}: "Buffet por quilo" e alguns itens unitários. Idempotente. */
@Component
@Profile("dev")
@Order(11)
class DadosDeExemploCatalogo implements ApplicationRunner {

    private static final UUID BUFFET = UUID.fromString("01920000-0000-7000-8000-0000000000c1");
    private static final UUID BEBIDAS = UUID.fromString("01920000-0000-7000-8000-0000000000c2");
    private static final UUID SOBREMESAS = UUID.fromString("01920000-0000-7000-8000-0000000000c3");

    private final JdbcClient jdbc;

    DadosDeExemploCatalogo(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments argumentos) {
        categoria(BUFFET, "Buffet", 1);
        categoria(BEBIDAS, "Bebidas", 2);
        categoria(SOBREMESAS, "Sobremesas", 3);

        produto("b1", "Buffet por quilo", BUFFET, "POR_QUILO", "69.90", null);
        produto("b2", "Refrigerante lata", BEBIDAS, "UNITARIO", "6.00", "7894900011517");
        produto("b3", "Suco natural", BEBIDAS, "UNITARIO", "8.50", null);
        produto("b4", "Água mineral", BEBIDAS, "UNITARIO", "4.00", "7896064200015");
        produto("b5", "Pudim", SOBREMESAS, "UNITARIO", "7.00", null);
        produto("b6", "Sorvete", SOBREMESAS, "UNITARIO", "6.50", null);
    }

    private void categoria(UUID id, String nome, int ordem) {
        jdbc.sql("""
                        INSERT INTO catalogo_categoria (id, nome, ordem, versao, criado_em, atualizado_em)
                        VALUES (:id, :nome, :ordem, 0, now(), now()) ON CONFLICT (id) DO NOTHING
                        """).param("id", id).param("nome", nome).param("ordem", ordem).update();
    }

    private void produto(String sufixo, String nome, UUID categoria, String tipo, String preco, String codigo) {
        jdbc.sql("""
                        INSERT INTO catalogo_produto (id, nome, categoria_id, tipo, preco, codigo_barras, ativo, versao,
                            criado_em, atualizado_em)
                        VALUES (:id, :nome, :categoria, :tipo, :preco, :codigo, TRUE, 0, now(), now())
                        ON CONFLICT (id) DO NOTHING
                        """)
                .param("id", UUID.fromString("01920000-0000-7000-8000-0000000000" + sufixo))
                .param("nome", nome)
                .param("categoria", categoria)
                .param("tipo", tipo)
                .param("preco", new BigDecimal(preco))
                .param("codigo", codigo)
                .update();
    }
}
