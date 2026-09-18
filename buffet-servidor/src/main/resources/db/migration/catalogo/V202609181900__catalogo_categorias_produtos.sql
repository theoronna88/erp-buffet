-- Catálogo (seção 10.2 do plano). Sem campos fiscais: entram por migração na fase fiscal.
CREATE TABLE catalogo_categoria
(
    id            UUID PRIMARY KEY,
    nome          TEXT        NOT NULL,
    ordem         INT         NOT NULL,
    versao        BIGINT      NOT NULL,
    criado_em     TIMESTAMPTZ NOT NULL,
    atualizado_em TIMESTAMPTZ NOT NULL
);
CREATE UNIQUE INDEX catalogo_categoria_nome_uidx ON catalogo_categoria (lower(nome));

CREATE TABLE catalogo_produto
(
    id            UUID PRIMARY KEY,
    nome          TEXT           NOT NULL,
    categoria_id  UUID           NOT NULL REFERENCES catalogo_categoria (id),
    tipo          TEXT           NOT NULL,
    -- Por quilo (POR_QUILO) ou por unidade (UNITARIO).
    preco         NUMERIC(12, 2) NOT NULL CHECK (preco > 0),
    codigo_barras TEXT,
    ativo         BOOLEAN        NOT NULL,
    versao        BIGINT         NOT NULL,
    criado_em     TIMESTAMPTZ    NOT NULL,
    atualizado_em TIMESTAMPTZ    NOT NULL
);
CREATE UNIQUE INDEX catalogo_produto_codigo_barras_uidx ON catalogo_produto (codigo_barras) WHERE codigo_barras IS NOT NULL;
