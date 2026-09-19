#!/usr/bin/env bash
# Restaura um backup: infra/linux/restaurar.sh buffet-AAAAMMDD-HHMM.dump
# Para o servidor, recria os dados a partir do arquivo (substitui tudo) e inicia o servidor de novo.
set -euo pipefail
cd "$(dirname "$0")"
ARQUIVO="${1:?informe o arquivo, ex.: buffet-20260919-2330.dump (da pasta de backup)}"
read -r -p "Isto SUBSTITUI todos os dados atuais pelos de $ARQUIVO. Continuar? [s/N] " resposta
[ "$resposta" = "s" ] || exit 1
docker compose stop servidor
docker compose exec -T backup pg_restore --clean --if-exists --no-owner -1 -d buffet "/backup/$ARQUIVO"
docker compose start servidor
echo "Restaurado. O servidor está iniciando."
