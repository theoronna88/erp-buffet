-- Sessão do operador (seção 10.1 do plano): uma por terminal; o token só existe no terminal, aqui fica o hash.
CREATE TABLE acesso_sessao_operador
(
    token_hash    TEXT PRIMARY KEY,
    operador_id   UUID        NOT NULL REFERENCES acesso_operador (id),
    terminal_id   UUID        NOT NULL UNIQUE REFERENCES acesso_terminal (id),
    criado_em     TIMESTAMPTZ NOT NULL,
    atualizado_em TIMESTAMPTZ NOT NULL,
    expira_em     TIMESTAMPTZ NOT NULL
);
CREATE INDEX acesso_sessao_operador_operador_idx ON acesso_sessao_operador (operador_id);
