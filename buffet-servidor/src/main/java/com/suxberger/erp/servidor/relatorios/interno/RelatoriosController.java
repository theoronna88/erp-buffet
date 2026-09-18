package com.suxberger.erp.servidor.relatorios.interno;

import com.suxberger.erp.contrato.acesso.Permissao;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.relatorios.RelatorioDeProducao;
import com.suxberger.erp.contrato.relatorios.RelatorioDeVendas;
import com.suxberger.erp.servidor.acesso.ExigePermissao;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/relatorios")
@ExigePermissao(Permissao.VER_RELATORIOS)
class RelatoriosController {

    static final int DIAS_MAXIMOS = 366;

    private final ConsultasDeVendas consultas;
    private final ConsultasDeProducao producao;
    private final ZoneId fuso;

    RelatoriosController(
            ConsultasDeVendas consultas, ConsultasDeProducao producao, @Value("${buffet.fuso-horario}") String fuso) {
        this.consultas = consultas;
        this.producao = producao;
        this.fuso = ZoneId.of(fuso);
    }

    /** Vendas de {@code de} a {@code ate}, inclusive (datas no fuso do restaurante). */
    @GetMapping("/vendas")
    RelatorioDeVendas vendas(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        validar(de, ate);
        return consultas.vendas(de, ate, fuso);
    }

    /** Custo da produção, CMV e desperdício por preparação, de {@code de} a {@code ate}, inclusive. */
    @GetMapping("/producao")
    RelatorioDeProducao producao(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        validar(de, ate);
        return producao.producao(de, ate, fuso);
    }

    private static void validar(LocalDate de, LocalDate ate) {
        if (ate.isBefore(de)) {
            throw new ErroNegocioException(CodigoErro.REQUISICAO_INVALIDA, "A data final é anterior à inicial.");
        }
        if (ChronoUnit.DAYS.between(de, ate) >= DIAS_MAXIMOS) {
            throw new ErroNegocioException(
                    CodigoErro.REQUISICAO_INVALIDA, "Escolha um período de até " + DIAS_MAXIMOS + " dias.");
        }
    }
}
