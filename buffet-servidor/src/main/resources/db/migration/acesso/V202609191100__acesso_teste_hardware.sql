-- Testes remotos de hardware (seção 10.2 do plano): o técnico pede, o terminal executa e devolve.
CREATE TABLE acesso_teste_hardware
(
    id                UUID PRIMARY KEY,
    terminal_id       UUID        NOT NULL REFERENCES acesso_terminal (id),
    tipo              TEXT        NOT NULL,
    status            TEXT        NOT NULL,
    resultado         TEXT,
    solicitado_por_id UUID        NOT NULL,
    criado_em         TIMESTAMPTZ NOT NULL,
    concluido_em      TIMESTAMPTZ
);
CREATE INDEX acesso_teste_hardware_terminal_idx ON acesso_teste_hardware (terminal_id, criado_em);
