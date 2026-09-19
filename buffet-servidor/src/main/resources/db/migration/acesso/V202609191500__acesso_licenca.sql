-- Licença do restaurante (Fase 6): arquivo assinado pela empresa. A última instalada vale.
CREATE TABLE acesso_licenca
(
    id            UUID PRIMARY KEY,
    conteudo      TEXT        NOT NULL,
    restaurante   TEXT        NOT NULL,
    terminais     INT         NOT NULL,
    valida_ate    DATE        NOT NULL,
    carencia_dias INT         NOT NULL,
    emitida_em    DATE        NOT NULL,
    instalada_em  TIMESTAMPTZ NOT NULL
);
