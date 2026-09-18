package com.suxberger.erp.contrato.acesso;

import com.suxberger.erp.contrato.hardware.ConfiguracaoHardware;
import com.suxberger.erp.contrato.hardware.Impressora;
import com.suxberger.erp.contrato.hardware.ModoImpressao;
import java.util.List;
import java.util.UUID;

/**
 * {@code GET /api/v1/terminais/eu}: o que o próprio terminal precisa para funcionar.
 *
 * @param impressoras as impressoras cadastradas que a configuração referencia, já resolvidas
 * @param modoImpressao definido no servidor para todos os terminais
 */
public record ConfiguracaoDoTerminal(
        UUID id,
        String nome,
        TelaInicial telaInicial,
        ConfiguracaoHardware configuracao,
        List<Impressora> impressoras,
        ModoImpressao modoImpressao) {}
