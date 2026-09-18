-- Sessão de caixa, movimentos e conferência (seção 10.4 do plano).
CREATE TABLE financeiro_sessao_caixa
(
    id                      UUID PRIMARY KEY,
    terminal_id             UUID           NOT NULL,
    operador_id             UUID           NOT NULL,
    status                  TEXT           NOT NULL,
    aberta_em               TIMESTAMPTZ    NOT NULL,
    fechada_em              TIMESTAMPTZ,
    fechada_por_operador_id UUID,
    fundo_troco             NUMERIC(12, 2) NOT NULL CHECK (fundo_troco >= 0),
    versao                  BIGINT         NOT NULL,
    criado_em               TIMESTAMPTZ    NOT NULL,
    atualizado_em           TIMESTAMPTZ    NOT NULL
);
-- Uma sessão aberta por terminal.
CREATE UNIQUE INDEX financeiro_sessao_caixa_aberta_uidx ON financeiro_sessao_caixa (terminal_id) WHERE status = 'ABERTA';

CREATE TABLE financeiro_movimento_caixa
(
    id            UUID PRIMARY KEY,
    sessao_id     UUID           NOT NULL REFERENCES financeiro_sessao_caixa (id),
    tipo          TEXT           NOT NULL,
    forma         TEXT           NOT NULL,
    valor         NUMERIC(12, 2) NOT NULL CHECK (valor > 0),
    comanda_id    UUID,
    motivo        TEXT,
    operador_id   UUID,
    registrado_em TIMESTAMPTZ    NOT NULL
);
CREATE INDEX financeiro_movimento_caixa_sessao_idx ON financeiro_movimento_caixa (sessao_id);
-- Um recebimento por comanda e forma: o evento de fechamento pode ser reenviado sem duplicar.
CREATE UNIQUE INDEX financeiro_movimento_caixa_venda_uidx
    ON financeiro_movimento_caixa (comanda_id, forma, tipo) WHERE comanda_id IS NOT NULL;

CREATE TABLE financeiro_conferencia_caixa
(
    sessao_id UUID           NOT NULL REFERENCES financeiro_sessao_caixa (id),
    forma     TEXT           NOT NULL,
    esperado  NUMERIC(12, 2) NOT NULL,
    contado   NUMERIC(12, 2) NOT NULL,
    diferenca NUMERIC(12, 2) NOT NULL,
    PRIMARY KEY (sessao_id, forma)
);
