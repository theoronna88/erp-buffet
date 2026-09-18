package com.suxberger.erp.servidor;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/** Verifica as fronteiras entre os módulos de negócio (seção 8.2 do plano). Faz parte do build. */
class ModularidadeTest {

    private final ApplicationModules modulos = ApplicationModules.of(ServidorApplication.class);

    @Test
    void fronteirasEntreModulosSaoRespeitadas() {
        modulos.verify();
    }

    @Test
    void todosOsModulosDoPlanoExistem() {
        assertThat(modulos.stream().map(ApplicationModule::getIdentifier).map(Object::toString))
                .containsExactlyInAnyOrder(
                        "acesso",
                        "catalogo",
                        "vendas",
                        "financeiro",
                        "relatorios",
                        "estoque",
                        "producao",
                        "fiscal",
                        "plataforma");
    }

    @Test
    void geraDocumentacaoDosModulos() {
        // Diagramas e fichas dos módulos em target/spring-modulith-docs
        new Documenter(modulos).writeDocumentation();
    }
}
