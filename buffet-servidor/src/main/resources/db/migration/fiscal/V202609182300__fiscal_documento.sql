-- Documentos fiscais (seção 13.2 do plano). Até a fase fiscal, só registros NAO_EMITIDO.
CREATE TABLE fiscal_documento
(
    id                   UUID PRIMARY KEY,
    comanda_id           UUID           NOT NULL UNIQUE,
    numero_comanda       INT            NOT NULL,
    tipo                 TEXT           NOT NULL,
    status               TEXT           NOT NULL,
    documento_consumidor TEXT,
    total                NUMERIC(12, 2) NOT NULL,
    mensagem             TEXT,
    versao               BIGINT         NOT NULL,
    criado_em            TIMESTAMPTZ    NOT NULL,
    atualizado_em        TIMESTAMPTZ    NOT NULL
);
CREATE INDEX fiscal_documento_status_idx ON fiscal_documento (status);
