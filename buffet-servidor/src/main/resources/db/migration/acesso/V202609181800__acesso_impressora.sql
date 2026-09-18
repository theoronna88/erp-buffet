-- Impressoras cadastradas com nome (decisão D19 do plano). Os terminais as referenciam por finalidade.
CREATE TABLE acesso_impressora
(
    id            UUID PRIMARY KEY,
    nome          TEXT        NOT NULL,
    tipo          TEXT        NOT NULL,
    ativa         BOOLEAN     NOT NULL,
    ip            TEXT,
    porta         INT,
    terminal_id   UUID REFERENCES acesso_terminal (id),
    porta_serial  TEXT,
    baud          INT,
    colunas       INT         NOT NULL,
    cortar_papel  BOOLEAN     NOT NULL,
    tem_gaveta    BOOLEAN     NOT NULL,
    versao        BIGINT      NOT NULL,
    criado_em     TIMESTAMPTZ NOT NULL,
    atualizado_em TIMESTAMPTZ NOT NULL
);
CREATE UNIQUE INDEX acesso_impressora_nome_uidx ON acesso_impressora (lower(nome));
