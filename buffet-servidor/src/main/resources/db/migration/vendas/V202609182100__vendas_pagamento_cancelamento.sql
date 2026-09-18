-- Pagamentos da comanda e dados de cancelamento (seção 10.3 do plano).
CREATE TABLE vendas_pagamento
(
    id             UUID PRIMARY KEY,
    comanda_id     UUID           NOT NULL REFERENCES vendas_comanda (id),
    forma          TEXT           NOT NULL,
    valor          NUMERIC(12, 2) NOT NULL CHECK (valor > 0),
    -- Só em dinheiro: o que o cliente entregou; valor_recebido - valor = troco.
    valor_recebido NUMERIC(12, 2),
    registrado_em  TIMESTAMPTZ    NOT NULL,
    operador_id    UUID           NOT NULL
);
CREATE INDEX vendas_pagamento_comanda_idx ON vendas_pagamento (comanda_id);

ALTER TABLE vendas_comanda
    ADD COLUMN cancelada_em                 TIMESTAMPTZ,
    ADD COLUMN cancelada_por_operador_id    UUID,
    ADD COLUMN cancelamento_autorizado_por  UUID,
    ADD COLUMN motivo_cancelamento          TEXT;
