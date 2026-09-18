-- Estoque e produção (Fase 5): o Gerente ganha as duas permissões novas; papel padrão Cozinha lança a produção.
INSERT INTO acesso_papel_permissao (papel_id, permissao)
VALUES ('01920000-0000-7000-8000-000000000003', 'GERENCIAR_ESTOQUE'),
       ('01920000-0000-7000-8000-000000000003', 'REGISTRAR_PRODUCAO')
ON CONFLICT DO NOTHING;

INSERT INTO acesso_papel (id, nome, de_sistema, versao, criado_em, atualizado_em)
VALUES ('01920000-0000-7000-8000-000000000005', 'Cozinha', TRUE, 0, now(), now())
ON CONFLICT DO NOTHING;
INSERT INTO acesso_papel_permissao (papel_id, permissao)
VALUES ('01920000-0000-7000-8000-000000000005', 'REGISTRAR_PRODUCAO')
ON CONFLICT DO NOTHING;
