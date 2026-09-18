-- Reabertura de comanda (invariante 8): cada fechamento é numerado e guarda a sessão de caixa em que ocorreu.
ALTER TABLE vendas_comanda
    ADD COLUMN fechamentos                INT NOT NULL DEFAULT 0,
    ADD COLUMN sessao_caixa_fechamento_id UUID;
UPDATE vendas_comanda SET fechamentos = 1 WHERE status = 'FECHADA';
CREATE INDEX vendas_comanda_sessao_fechamento_idx ON vendas_comanda (sessao_caixa_fechamento_id);
