-- Um documento por fechamento da comanda: a reabertura cancela o do fechamento desfeito.
ALTER TABLE fiscal_documento ADD COLUMN fechamento INT NOT NULL DEFAULT 1;
ALTER TABLE fiscal_documento DROP CONSTRAINT fiscal_documento_comanda_id_key;
ALTER TABLE fiscal_documento ADD CONSTRAINT fiscal_documento_comanda_fechamento_key UNIQUE (comanda_id, fechamento);
