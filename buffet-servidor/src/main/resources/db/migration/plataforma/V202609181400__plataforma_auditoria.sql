-- Trilha de auditoria (seção 9.7 do plano). Somente inclusão: o trigger recusa alteração e exclusão.
CREATE TABLE plataforma_auditoria
(
    id             UUID PRIMARY KEY,
    ocorrido_em    TIMESTAMPTZ NOT NULL DEFAULT now(),
    terminal_id    UUID,
    operador_id    UUID,
    autorizador_id UUID,
    acao           TEXT        NOT NULL,
    entidade       TEXT        NOT NULL,
    entidade_id    UUID,
    detalhes       JSONB       NOT NULL DEFAULT '{}'
);
CREATE INDEX plataforma_auditoria_ocorrido_em_idx ON plataforma_auditoria (ocorrido_em);
CREATE INDEX plataforma_auditoria_entidade_idx ON plataforma_auditoria (entidade, entidade_id);

CREATE FUNCTION plataforma_auditoria_somente_inclusao() RETURNS trigger AS
$$
BEGIN
    RAISE EXCEPTION 'plataforma_auditoria é somente inclusão';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER plataforma_auditoria_somente_inclusao
    BEFORE UPDATE OR DELETE OR TRUNCATE
    ON plataforma_auditoria
    FOR EACH STATEMENT
EXECUTE FUNCTION plataforma_auditoria_somente_inclusao();
