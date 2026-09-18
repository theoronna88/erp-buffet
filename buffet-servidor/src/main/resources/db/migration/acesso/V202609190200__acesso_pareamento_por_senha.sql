-- Pareamento passa a ser feito pelo técnico com a senha de instalação (definida na instalação do servidor).
-- Os códigos de pareamento gerados pela gerência deixam de existir.
DROP TABLE acesso_codigo_pareamento;

-- Terminais e hardware ficam só com o técnico (papel Suporte): a gerência não mexe nisso.
DELETE FROM acesso_papel_permissao
WHERE papel_id = '01920000-0000-7000-8000-000000000003'
  AND permissao IN ('CONFIGURAR_TERMINAIS', 'TESTAR_HARDWARE');
