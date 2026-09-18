-- Uma comanda reaberta e fechada de novo tem recebimentos de cada fechamento; a reabertura os estorna.
ALTER TABLE financeiro_movimento_caixa ADD COLUMN fechamento INT;
UPDATE financeiro_movimento_caixa SET fechamento = 1 WHERE comanda_id IS NOT NULL;
DROP INDEX financeiro_movimento_caixa_venda_uidx;
CREATE UNIQUE INDEX financeiro_movimento_caixa_venda_uidx
    ON financeiro_movimento_caixa (comanda_id, fechamento, forma, tipo) WHERE comanda_id IS NOT NULL;
