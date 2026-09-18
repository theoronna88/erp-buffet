package com.suxberger.erp.servidor.acesso.sessao;

import java.time.Instant;
import java.util.UUID;

record SessaoAberta(String tokenHash, UUID operadorId, UUID terminalId, Instant expiraEm) {}
