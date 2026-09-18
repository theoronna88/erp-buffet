-- Comanda e itens (seção 10.3 do plano).
CREATE TABLE vendas_comanda
(
    id                               UUID PRIMARY KEY,
    numero                           INT            NOT NULL CHECK (numero BETWEEN 1 AND 99999),
    status                           TEXT           NOT NULL,
    aberta_em                        TIMESTAMPTZ    NOT NULL,
    aberta_por_operador_id           UUID           NOT NULL,
    fechada_em                       TIMESTAMPTZ,
    fechada_por_operador_id          UUID,
    terminal_fechamento_id           UUID,
    documento_consumidor             TEXT,
    tipo_documento_fiscal_solicitado TEXT,
    desconto                         NUMERIC(12, 2) NOT NULL DEFAULT 0,
    versao                           BIGINT         NOT NULL,
    criado_em                        TIMESTAMPTZ    NOT NULL,
    atualizado_em                    TIMESTAMPTZ    NOT NULL
);
-- Uma comanda aberta por número (seção 9.3); o número volta a ficar livre ao fechar ou cancelar.
CREATE UNIQUE INDEX vendas_comanda_numero_aberta_uidx ON vendas_comanda (numero) WHERE status = 'ABERTA';
CREATE INDEX vendas_comanda_status_idx ON vendas_comanda (status);

CREATE TABLE vendas_item_comanda
(
    id                           UUID PRIMARY KEY,
    comanda_id                   UUID           NOT NULL REFERENCES vendas_comanda (id),
    tipo                         TEXT           NOT NULL,
    produto_id                   UUID           NOT NULL,
    descricao                    TEXT           NOT NULL,
    peso_gramas                  INT,
    preco_kg                     NUMERIC(12, 2),
    quantidade                   INT,
    preco_unitario               NUMERIC(12, 2),
    valor_total                  NUMERIC(12, 2) NOT NULL,
    lancado_em                   TIMESTAMPTZ    NOT NULL,
    operador_id                  UUID           NOT NULL,
    terminal_id                  UUID           NOT NULL,
    cancelado                    BOOLEAN        NOT NULL DEFAULT FALSE,
    cancelado_em                 TIMESTAMPTZ,
    cancelado_por_operador_id    UUID,
    autorizado_por_operador_id   UUID,
    motivo_cancelamento          TEXT
);
CREATE INDEX vendas_item_comanda_comanda_idx ON vendas_item_comanda (comanda_id);
