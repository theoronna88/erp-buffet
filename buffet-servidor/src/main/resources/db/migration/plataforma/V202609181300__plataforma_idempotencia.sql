-- Respostas de requisições de escrita já executadas, por chave de idempotência (seção 9.6 do plano).
-- A linha é inserida no início da requisição, na mesma transação do comando: uma segunda requisição
-- com a mesma chave espera o commit da primeira e então devolve a resposta gravada.
CREATE TABLE plataforma_idempotencia
(
    chave           UUID PRIMARY KEY,
    metodo          TEXT        NOT NULL,
    caminho         TEXT        NOT NULL,
    hash_requisicao TEXT        NOT NULL,
    status_http     INT,
    content_type    TEXT,
    location        TEXT,
    corpo_resposta  BYTEA,
    criado_em       TIMESTAMPTZ NOT NULL DEFAULT now(),
    atualizado_em   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX plataforma_idempotencia_criado_em_idx ON plataforma_idempotencia (criado_em);
