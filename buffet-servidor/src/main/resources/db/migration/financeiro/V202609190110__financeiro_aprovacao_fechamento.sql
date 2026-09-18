-- Fechamento que não bateu: justificativa do operador e decisão do gerente (aprovar ou corrigir).
ALTER TABLE financeiro_conferencia_caixa
    ADD COLUMN contado_operador NUMERIC(12, 2);
UPDATE financeiro_conferencia_caixa SET contado_operador = contado;
ALTER TABLE financeiro_conferencia_caixa
    ALTER COLUMN contado_operador SET NOT NULL;

CREATE TABLE financeiro_fechamento_caixa
(
    sessao_id              UUID PRIMARY KEY REFERENCES financeiro_sessao_caixa (id),
    divergente             BOOLEAN     NOT NULL,
    justificativa_operador TEXT,
    operador_id            UUID        NOT NULL,
    contado_em             TIMESTAMPTZ NOT NULL,
    decisao                TEXT,
    parecer                TEXT,
    aprovador_id           UUID,
    decidido_em            TIMESTAMPTZ
);
