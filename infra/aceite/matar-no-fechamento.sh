#!/bin/bash
# Aceite da Fase 3: servidor morto no meio do fechamento; o reenvio com a mesma chave fecha uma única vez.
#
# Pré-requisitos: PostgreSQL de desenvolvimento no ar (infra/docker-compose.dev.yml) e ./mvnw install -DskipTests.
# Uso: infra/aceite/matar-no-fechamento.sh [segundos antes do kill -9]   (ex.: 0, 0.02, 0.3)
# Esperado em qualquer atraso: comanda FECHADA, 1 movimento de caixa, 1 documento fiscal, 0 eventos pendentes.
set -u
cd "$(dirname "$0")/../.."
S=$(mktemp -d)
ATRASO=${1:-0}
T1='-H X-Terminal-Id:01920000-0000-7000-8000-0000000000d1 -H X-Terminal-Chave:dev-chave-terminal-1'
T2='-H X-Terminal-Id:01920000-0000-7000-8000-0000000000d2 -H X-Terminal-Chave:dev-chave-terminal-2'
J='-H Content-Type:application/json'
subir() {
  (./mvnw -B -q -pl buffet-servidor spring-boot:run -Dspring-boot.run.profiles=dev > $S/servidor.log 2>&1 &)
  for i in $(seq 1 90); do curl -s localhost:8080/actuator/health >/dev/null && return; sleep 1; done
  echo "servidor não subiu"; exit 1
}
sql() { docker exec erp-buffet-dev-postgres-1 psql -U buffet -d buffet -tA -c "$1"; }
pid() { lsof -tiTCP:8080 -sTCP:LISTEN; }

[ -z "$(pid)" ] && subir
TOK1=$(curl -s $T1 $J -d '{"pin":"1111"}' localhost:8080/api/v1/sessoes | python3 -c 'import sys,json;print(json.load(sys.stdin)["token"])')
TOK2=$(curl -s $T2 $J -d '{"pin":"2222"}' localhost:8080/api/v1/sessoes | python3 -c 'import sys,json;print(json.load(sys.stdin)["token"])')
curl -s -o /dev/null $T2 $J -H "Authorization: Bearer $TOK2" -d '{"fundoTroco":100}' localhost:8080/api/v1/caixa/sessoes
N=$((RANDOM % 900 + 100))
COMANDA=$(curl -s $T1 $J -H "Authorization: Bearer $TOK1" -H "Idempotency-Key: $(uuidgen)" \
  -d '{"produtoId":"01920000-0000-7000-8000-0000000000b1","pesoGramas":520}' \
  localhost:8080/api/v1/comandas/por-numero/$N/pesagens | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])')
curl -s -o /dev/null $T2 $J -H "Authorization: Bearer $TOK2" -H "Idempotency-Key: $(uuidgen)" \
  -d '{"forma":"PIX","valor":36.35}' localhost:8080/api/v1/comandas/$COMANDA/pagamentos
CHAVE=$(uuidgen)
echo "comanda $N ($COMANDA), chave $CHAVE, atraso antes do kill: ${ATRASO}s"

# Fechamento em segundo plano e kill -9 logo em seguida.
(curl -s -m 5 -o $S/primeira.txt -w "%{http_code}" $T2 $J -H "Authorization: Bearer $TOK2" -H "Idempotency-Key: $CHAVE" \
  -d '{}' localhost:8080/api/v1/comandas/$COMANDA/fechamento > $S/primeira.status 2>/dev/null &)
sleep $ATRASO
kill -9 $(pid)
sleep 1
echo "primeira tentativa: HTTP $(cat $S/primeira.status 2>/dev/null) (000 = sem resposta)"
echo "no banco logo após a queda: status=$(sql "select status from vendas_comanda where id='$COMANDA'")"

subir
# O terminal repete com a mesma chave ao reconectar.
R=$(curl -s -D $S/cab.txt $T2 $J -H "Authorization: Bearer $TOK2" -H "Idempotency-Key: $CHAVE" -d '{}' \
  localhost:8080/api/v1/comandas/$COMANDA/fechamento)
echo "reenvio: $(head -1 $S/cab.txt | tr -d '\r') $(grep -i idempotency-replayed $S/cab.txt | tr -d '\r') status=$(echo $R | python3 -c 'import sys,json;print(json.load(sys.stdin).get("status"))')"
sleep 3
echo "comanda: $(sql "select status from vendas_comanda where id='$COMANDA'")"
echo "movimentos de caixa da comanda: $(sql "select count(*) from financeiro_movimento_caixa where comanda_id='$COMANDA'")"
echo "documentos fiscais da comanda: $(sql "select count(*)||' '||string_agg(status,',') from fiscal_documento where comanda_id='$COMANDA'")"
echo "eventos pendentes: $(sql "select count(*) from event_publication where completion_date is null")"
