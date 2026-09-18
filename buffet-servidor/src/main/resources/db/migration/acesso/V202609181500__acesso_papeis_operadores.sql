-- Papéis (pacotes de permissões) e operadores (seção 10.1 do plano).
CREATE TABLE acesso_papel
(
    id            UUID PRIMARY KEY,
    nome          TEXT        NOT NULL,
    de_sistema    BOOLEAN     NOT NULL DEFAULT FALSE,
    versao        BIGINT      NOT NULL,
    criado_em     TIMESTAMPTZ NOT NULL,
    atualizado_em TIMESTAMPTZ NOT NULL
);
CREATE UNIQUE INDEX acesso_papel_nome_uidx ON acesso_papel (lower(nome));

CREATE TABLE acesso_papel_permissao
(
    papel_id  UUID NOT NULL REFERENCES acesso_papel (id) ON DELETE CASCADE,
    permissao TEXT NOT NULL,
    PRIMARY KEY (papel_id, permissao)
);

CREATE TABLE acesso_operador
(
    id            UUID PRIMARY KEY,
    nome          TEXT        NOT NULL,
    pin_hash      TEXT        NOT NULL,
    ativo         BOOLEAN     NOT NULL,
    versao        BIGINT      NOT NULL,
    criado_em     TIMESTAMPTZ NOT NULL,
    atualizado_em TIMESTAMPTZ NOT NULL
);

CREATE TABLE acesso_operador_papel
(
    operador_id UUID NOT NULL REFERENCES acesso_operador (id) ON DELETE CASCADE,
    papel_id    UUID NOT NULL REFERENCES acesso_papel (id),
    PRIMARY KEY (operador_id, papel_id)
);

-- Papéis padrão (seção 9.5): editáveis, não excluíveis. Ids fixos para referência nos dados de exemplo.
INSERT INTO acesso_papel (id, nome, de_sistema, versao, criado_em, atualizado_em)
VALUES ('01920000-0000-7000-8000-000000000001', 'Balança', TRUE, 0, now(), now()),
       ('01920000-0000-7000-8000-000000000002', 'Caixa', TRUE, 0, now(), now()),
       ('01920000-0000-7000-8000-000000000003', 'Gerente', TRUE, 0, now(), now()),
       ('01920000-0000-7000-8000-000000000004', 'Suporte', TRUE, 0, now(), now());

INSERT INTO acesso_papel_permissao (papel_id, permissao)
VALUES ('01920000-0000-7000-8000-000000000001', 'OPERAR_BALANCA'),
       ('01920000-0000-7000-8000-000000000001', 'LANCAR_ITEM'),
       ('01920000-0000-7000-8000-000000000002', 'LANCAR_ITEM'),
       ('01920000-0000-7000-8000-000000000002', 'FECHAR_COMANDA'),
       ('01920000-0000-7000-8000-000000000002', 'OPERAR_CAIXA'),
       ('01920000-0000-7000-8000-000000000004', 'CONFIGURAR_TERMINAIS'),
       ('01920000-0000-7000-8000-000000000004', 'TESTAR_HARDWARE'),
       ('01920000-0000-7000-8000-000000000004', 'GERENCIAR_OPERADORES'),
       ('01920000-0000-7000-8000-000000000004', 'VER_RELATORIOS');

-- Gerente: todas as permissões.
INSERT INTO acesso_papel_permissao (papel_id, permissao)
SELECT '01920000-0000-7000-8000-000000000003', p
FROM unnest(ARRAY ['OPERAR_BALANCA', 'LANCAR_ITEM', 'FECHAR_COMANDA', 'CANCELAR_ITEM', 'DAR_DESCONTO',
    'REABRIR_COMANDA', 'CANCELAR_COMANDA', 'OPERAR_CAIXA', 'SANGRIA', 'GERENCIAR_CADASTROS', 'VER_RELATORIOS',
    'GERENCIAR_OPERADORES', 'GERENCIAR_PAPEIS', 'CONFIGURAR_TERMINAIS', 'TESTAR_HARDWARE']) AS p;
