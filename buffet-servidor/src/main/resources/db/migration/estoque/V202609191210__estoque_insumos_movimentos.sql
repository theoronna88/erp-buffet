-- Insumos com saldo e custo médio ponderado, e o extrato de movimentos (Fase 5).
CREATE TABLE estoque_insumo
(
    id             UUID PRIMARY KEY,
    nome           TEXT           NOT NULL,
    unidade        TEXT           NOT NULL,
    estoque_minimo NUMERIC(12, 3) NOT NULL DEFAULT 0,
    saldo          NUMERIC(12, 3) NOT NULL DEFAULT 0,
    custo_medio    NUMERIC(14, 4) NOT NULL DEFAULT 0,
    ativo          BOOLEAN        NOT NULL,
    versao         BIGINT         NOT NULL,
    criado_em      TIMESTAMPTZ    NOT NULL,
    atualizado_em  TIMESTAMPTZ    NOT NULL
);
CREATE UNIQUE INDEX estoque_insumo_nome_uidx ON estoque_insumo (lower(nome));

CREATE TABLE estoque_movimento
(
    id               UUID PRIMARY KEY,
    insumo_id        UUID           NOT NULL REFERENCES estoque_insumo (id),
    tipo             TEXT           NOT NULL,
    quantidade       NUMERIC(12, 3) NOT NULL,
    valor            NUMERIC(14, 2) NOT NULL,
    saldo_apos       NUMERIC(12, 3) NOT NULL,
    custo_medio_apos NUMERIC(14, 4) NOT NULL,
    descricao        TEXT,
    -- Lançamento de produção que causou a baixa: a mesma baixa nunca é feita duas vezes.
    referencia_id    UUID,
    operador_id      UUID,
    registrado_em    TIMESTAMPTZ    NOT NULL
);
CREATE INDEX estoque_movimento_insumo_idx ON estoque_movimento (insumo_id, registrado_em);
CREATE UNIQUE INDEX estoque_movimento_producao_uidx
    ON estoque_movimento (referencia_id, insumo_id) WHERE tipo = 'PRODUCAO';
