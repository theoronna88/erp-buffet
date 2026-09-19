#!/usr/bin/env bash
# Backup do banco nos horários de $HORARIOS (ex.: "15:30 23:30"), guardando $DIAS dias. Roda no contêiner "backup".
set -u
echo "Backup do ERP Buffet: horários ${HORARIOS}, guardando ${DIAS} dias em /backup"
ultimo=""
while true; do
  agora="$(date +%H:%M)"
  for horario in ${HORARIOS}; do
    if [ "$agora" = "$horario" ] && [ "$ultimo" != "$(date +%F)-$horario" ]; then
      arquivo="/backup/buffet-$(date +%Y%m%d-%H%M).dump"
      if pg_dump -F c -f "$arquivo"; then
        echo "$(date '+%F %T') ok $(basename "$arquivo")" | tee -a /backup/backup.log
      else
        echo "$(date '+%F %T') FALHOU" | tee -a /backup/backup.log
      fi
      find /backup -name 'buffet-*.dump' -mtime +"${DIAS}" -delete
      ultimo="$(date +%F)-$horario"
    fi
  done
  sleep 20
done
