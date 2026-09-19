package com.suxberger.erp.servidor.acesso.licenca;

import com.suxberger.erp.contrato.licenca.SituacaoLicenca;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.contributor.Status;
import org.springframework.stereotype.Component;

/**
 * Licença no {@code /actuator/health} (para o suporte ver pelo monitoramento): vencendo, em carência ou vencida vira
 * {@code WARNING} (responde 200; o bloqueio é feito nos endpoints, não no health).
 */
@Component("licenca")
class SaudeDaLicenca implements HealthIndicator {

    private final ServicoDeLicenca licencas;

    SaudeDaLicenca(ServicoDeLicenca licencas) {
        this.licencas = licencas;
    }

    @Override
    public Health health() {
        SituacaoLicenca situacao = licencas.situacao();
        Health.Builder saude =
                switch (situacao.estado()) {
                    case NAO_EXIGIDA, VALIDA -> Health.up();
                    case VENCENDO, EM_CARENCIA, VENCIDA, SEM_LICENCA -> Health.status(new Status("WARNING"));
                };
        saude.withDetail("estado", situacao.estado().name());
        if (situacao.validaAte() != null) {
            saude.withDetail("validaAte", situacao.validaAte().toString())
                    .withDetail("bloqueiaEm", situacao.bloqueiaEm().toString());
        }
        return saude.build();
    }
}
