package com.suxberger.erp.servidor.acesso.versao;

import com.suxberger.erp.contrato.api.VersaoDoSistema;
import com.suxberger.erp.contrato.erro.CodigoErro;
import com.suxberger.erp.servidor.acesso.LiberadoSemLicenca;
import com.suxberger.erp.servidor.acesso.seguranca.Publico;
import com.suxberger.erp.servidor.plataforma.ErroNegocioException;
import java.nio.file.Path;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Versão do servidor e o instalador do terminal, para o terminal conferir e se atualizar (antes de qualquer outra chamada). */
@RestController
@RequestMapping("/api/v1/versao")
@LiberadoSemLicenca
class VersaoController {

    private final Versoes versoes;

    VersaoController(Versoes versoes) {
        this.versoes = versoes;
    }

    @GetMapping
    @Publico
    VersaoDoSistema versao() {
        return versoes.atual();
    }

    @GetMapping("/instalador-do-terminal")
    @Publico
    ResponseEntity<Resource> instaladorDoTerminal() {
        Path instalador = versoes.instaladorDoTerminal()
                .orElseThrow(() -> new ErroNegocioException(
                        CodigoErro.RECURSO_NAO_ENCONTRADO, "Nenhum instalador do terminal publicado neste servidor."));
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(instalador.getFileName().toString())
                                .build()
                                .toString())
                .body(new FileSystemResource(instalador));
    }
}
