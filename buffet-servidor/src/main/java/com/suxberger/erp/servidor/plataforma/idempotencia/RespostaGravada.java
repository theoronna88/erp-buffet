package com.suxberger.erp.servidor.plataforma.idempotencia;

import java.util.Optional;

/** Resposta gravada de uma requisição idempotente. {@code statusHttp} vazio: a primeira execução não terminou. */
record RespostaGravada(
        String hashRequisicao,
        Optional<Integer> statusHttp,
        Optional<String> contentType,
        Optional<String> location,
        byte[] corpo) {}
