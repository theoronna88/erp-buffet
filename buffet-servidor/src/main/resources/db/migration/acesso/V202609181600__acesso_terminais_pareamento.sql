-- Terminais registrados e códigos de pareamento (seções 9.5 e 10.1 do plano).
CREATE TABLE acesso_terminal
(
    id                    UUID PRIMARY KEY,
    nome                  TEXT        NOT NULL,
    chave_hash            TEXT        NOT NULL,
    ativo                 BOOLEAN     NOT NULL,
    ultimo_contato_em     TIMESTAMPTZ,
    versao_app            TEXT,
    tela_inicial          TEXT        NOT NULL,
    configuracao_hardware JSONB       NOT NULL,
    hardware_detectado    JSONB       NOT NULL,
    versao                BIGINT      NOT NULL,
    criado_em             TIMESTAMPTZ NOT NULL,
    atualizado_em         TIMESTAMPTZ NOT NULL
);

CREATE TABLE acesso_codigo_pareamento
(
    id                     UUID PRIMARY KEY,
    codigo                 TEXT        NOT NULL UNIQUE,
    criado_por_operador_id UUID,
    nome_terminal          TEXT,
    -- Preenchido na criação para "substituir máquina"; no uso, recebe o terminal criado ou substituído.
    terminal_id            UUID REFERENCES acesso_terminal (id),
    expira_em              TIMESTAMPTZ NOT NULL,
    usado_em               TIMESTAMPTZ,
    versao                 BIGINT      NOT NULL,
    criado_em              TIMESTAMPTZ NOT NULL,
    atualizado_em          TIMESTAMPTZ NOT NULL
);
