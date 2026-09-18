-- Nova permissão: aprovar ou corrigir o fechamento de um caixa que não bateu. O papel Gerente tem todas.
INSERT INTO acesso_papel_permissao (papel_id, permissao)
VALUES ('01920000-0000-7000-8000-000000000003', 'APROVAR_FECHAMENTO_CAIXA')
ON CONFLICT DO NOTHING;
