-- Preparações do buffet e suas fichas técnicas (Fase 5).
CREATE TABLE producao_preparacao
(
    id            UUID PRIMARY KEY,
    nome          TEXT           NOT NULL,
    rendimento_kg NUMERIC(9, 3)  NOT NULL CHECK (rendimento_kg > 0),
    ativa         BOOLEAN        NOT NULL,
    versao        BIGINT         NOT NULL,
    criado_em     TIMESTAMPTZ    NOT NULL,
    atualizado_em TIMESTAMPTZ    NOT NULL
);
CREATE UNIQUE INDEX producao_preparacao_nome_uidx ON producao_preparacao (lower(nome));

-- Itens da ficha (o insumo pertence ao módulo estoque: referência sem chave estrangeira entre módulos).
CREATE TABLE producao_ficha_item
(
    preparacao_id UUID           NOT NULL REFERENCES producao_preparacao (id) ON DELETE CASCADE,
    insumo_id     UUID           NOT NULL,
    quantidade    NUMERIC(12, 3) NOT NULL CHECK (quantidade > 0),
    PRIMARY KEY (preparacao_id, insumo_id)
);
