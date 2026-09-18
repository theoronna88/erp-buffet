-- Produção do dia por preparação e sobras por cuba (Fase 5).
CREATE TABLE producao_lancamento
(
    id                    UUID PRIMARY KEY,
    data                  DATE           NOT NULL,
    preparacao_id         UUID           NOT NULL REFERENCES producao_preparacao (id),
    kg                    NUMERIC(9, 3)  NOT NULL CHECK (kg > 0),
    custo                 NUMERIC(12, 2) NOT NULL,
    operador_id           UUID           NOT NULL,
    registrado_em         TIMESTAMPTZ    NOT NULL,
    cancelado             BOOLEAN        NOT NULL DEFAULT FALSE,
    cancelado_em          TIMESTAMPTZ,
    cancelado_por_id      UUID,
    autorizado_por_id     UUID,
    motivo_cancelamento   TEXT,
    versao                BIGINT         NOT NULL,
    criado_em             TIMESTAMPTZ    NOT NULL,
    atualizado_em         TIMESTAMPTZ    NOT NULL
);
CREATE INDEX producao_lancamento_data_idx ON producao_lancamento (data);

CREATE TABLE producao_sobra
(
    id            UUID PRIMARY KEY,
    data          DATE          NOT NULL,
    preparacao_id UUID          NOT NULL REFERENCES producao_preparacao (id),
    cuba          TEXT          NOT NULL,
    kg            NUMERIC(9, 3) NOT NULL CHECK (kg > 0),
    destino       TEXT          NOT NULL,
    operador_id   UUID          NOT NULL,
    registrado_em TIMESTAMPTZ   NOT NULL,
    versao        BIGINT        NOT NULL,
    criado_em     TIMESTAMPTZ   NOT NULL,
    atualizado_em TIMESTAMPTZ   NOT NULL
);
CREATE INDEX producao_sobra_data_idx ON producao_sobra (data);
