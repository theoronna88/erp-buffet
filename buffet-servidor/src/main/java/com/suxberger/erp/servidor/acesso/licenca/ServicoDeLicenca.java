package com.suxberger.erp.servidor.acesso.licenca;

import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.contrato.licenca.SituacaoLicenca;
import com.suxberger.erp.contrato.ws.TipoMensagem;
import com.suxberger.erp.licenca.ArquivoDeLicenca;
import com.suxberger.erp.licenca.Chaves;
import com.suxberger.erp.licenca.Licenca;
import com.suxberger.erp.licenca.LicencaInvalida;
import com.suxberger.erp.servidor.acesso.LicencaApi;
import com.suxberger.erp.servidor.plataforma.Auditoria;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import com.suxberger.erp.servidor.plataforma.NotificadorTerminais;
import java.security.PublicKey;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Licença do restaurante: arquivo assinado pela empresa, conferido com a chave pública embutida. A última instalada
 * vale; ela define o limite de terminais e, vencida (depois da carência), bloqueia os terminais.
 */
@Service
public class ServicoDeLicenca implements LicencaApi {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final JdbcClient jdbc;
    private final Auditoria auditoria;
    private final NotificadorTerminais notificador;
    private final Clock relogio;
    private final ZoneId fuso;
    private final boolean exigir;
    private final int maximoSemLicenca;
    private final PublicKey chave;
    private final AtomicReference<Licenca> atual = new AtomicReference<>();

    ServicoDeLicenca(
            JdbcClient jdbc,
            Auditoria auditoria,
            NotificadorTerminais notificador,
            Clock relogio,
            @Value("${buffet.fuso-horario}") String fuso,
            @Value("${buffet.licenca.exigir:true}") boolean exigir,
            @Value("${buffet.licenca.maximo-terminais:0}") int maximoSemLicenca,
            @Value("${buffet.licenca.chave-publica:}") String chavePublica) {
        this.jdbc = jdbc;
        this.auditoria = auditoria;
        this.notificador = notificador;
        this.relogio = relogio;
        this.fuso = ZoneId.of(fuso);
        this.exigir = exigir;
        this.maximoSemLicenca = maximoSemLicenca;
        this.chave = chavePublica.isBlank() ? Chaves.publicaDaEmpresa() : Chaves.publica(chavePublica);
        carregar();
    }

    @Override
    public SituacaoLicenca situacao() {
        if (!exigir) {
            return new SituacaoLicenca(SituacaoLicenca.Estado.NAO_EXIGIDA, "", maximoSemLicenca, null, null, "");
        }
        Licenca licenca = atual.get();
        if (licenca == null) {
            return new SituacaoLicenca(
                    SituacaoLicenca.Estado.SEM_LICENCA,
                    "",
                    0,
                    null,
                    null,
                    "Nenhuma licença instalada. Chame o suporte para instalar a licença do restaurante.");
        }
        LocalDate hoje = LocalDate.now(relogio.withZone(fuso));
        Licenca.Situacao situacao = licenca.situacao(hoje);
        String mensagem =
                switch (situacao) {
                    case VALIDA -> "";
                    case VENCENDO ->
                        "A licença do sistema vence em " + DATA.format(licenca.validaAte())
                                + ". Renove com a empresa para não parar.";
                    case EM_CARENCIA ->
                        "A licença do sistema venceu em " + DATA.format(licenca.validaAte()) + ". O sistema para em "
                                + DATA.format(licenca.bloqueadaEm()) + " se não for renovada.";
                    case VENCIDA ->
                        "A licença do sistema venceu em " + DATA.format(licenca.validaAte())
                                + ". Renove com a empresa e instale a licença nova para voltar a operar.";
                };
        return new SituacaoLicenca(
                SituacaoLicenca.Estado.valueOf(situacao.name()),
                licenca.restaurante(),
                licenca.terminais(),
                licenca.validaAte(),
                licenca.bloqueadaEm(),
                mensagem);
    }

    @Override
    public int maximoTerminais() {
        if (!exigir) {
            return maximoSemLicenca;
        }
        Licenca licenca = atual.get();
        return licenca == null ? 0 : licenca.terminais();
    }

    /**
     * Confere e instala a licença.
     *
     * @throws ErroNegocioException {@code LICENCA_INVALIDA} se a assinatura não conferir ou a licença já estiver vencida
     */
    @Transactional
    public SituacaoLicenca instalar(String conteudo, Optional<java.util.UUID> autorizador) {
        Licenca licenca;
        try {
            licenca = ArquivoDeLicenca.ler(conteudo, chave);
        } catch (LicencaInvalida e) {
            throw new ErroNegocioException(CodigoErro.LICENCA_INVALIDA, e.getMessage());
        }
        if (licenca.situacao(LocalDate.now(relogio.withZone(fuso))) == Licenca.Situacao.VENCIDA) {
            throw new ErroNegocioException(
                    CodigoErro.LICENCA_INVALIDA,
                    "Esta licença já está vencida (" + DATA.format(licenca.validaAte()) + ").");
        }
        jdbc.sql("""
                        INSERT INTO acesso_licenca (id, conteudo, restaurante, terminais, valida_ate, carencia_dias,
                            emitida_em, instalada_em)
                        VALUES (:id, :conteudo, :restaurante, :terminais, :validaAte, :carencia, :emitidaEm, :agora)
                        ON CONFLICT (id) DO UPDATE SET instalada_em = EXCLUDED.instalada_em
                        """)
                .param("id", licenca.id())
                .param("conteudo", conteudo.strip())
                .param("restaurante", licenca.restaurante())
                .param("terminais", licenca.terminais())
                .param("validaAte", licenca.validaAte())
                .param("carencia", licenca.carenciaDias())
                .param("emitidaEm", licenca.emitidaEm())
                .param("agora", Timestamp.from(relogio.instant()))
                .update();
        atual.set(licenca);
        auditoria.registrar(
                "INSTALAR_LICENCA",
                "Licenca",
                Optional.of(licenca.id()),
                autorizador,
                Map.of(
                        "restaurante", licenca.restaurante(),
                        "terminais", licenca.terminais(),
                        "validaAte", licenca.validaAte().toString()));
        notificador.enviarParaTodos(TipoMensagem.LICENCA_ALTERADA, Map.of());
        return situacao();
    }

    /** A licença instalada por último (ao subir e depois de instalar). */
    private void carregar() {
        jdbc.sql("SELECT conteudo FROM acesso_licenca ORDER BY instalada_em DESC LIMIT 1")
                .query(String.class)
                .optional()
                .ifPresent(conteudo -> {
                    try {
                        atual.set(ArquivoDeLicenca.ler(conteudo, chave));
                    } catch (LicencaInvalida e) {
                        atual.set(null);
                    }
                });
    }
}
