-- Sessão de caixa em que o pagamento foi lançado (nula nos pagamentos anteriores a esta migração): o financeiro usa
-- para bloquear o fechamento do caixa com a comanda ainda aberta e o dinheiro recebido fora da conferência.
ALTER TABLE vendas_pagamento
    ADD COLUMN sessao_caixa_id UUID;
CREATE INDEX vendas_pagamento_sessao_caixa_idx ON vendas_pagamento (sessao_caixa_id);
