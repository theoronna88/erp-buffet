#!/usr/bin/env bash
# Prepara a instalação Linux uma vez: senhas geradas no .env, licença e pastas. Não sobrescreve um .env existente.
set -euo pipefail
cd "$(dirname "$0")"
if [ -f .env ]; then
  echo ".env já existe: instalação preparada. Para recomeçar, apague o .env (e os volumes, se quiser zerar o banco)."
  exit 1
fi
read -r -s -p "Senha de instalação (para parear os terminais, 8+ caracteres): " senha; echo
[ ${#senha} -ge 8 ] || { echo "Senha curta."; exit 1; }
read -r -s -p "PIN do Administrador (4 a 6 dígitos): " pin; echo
[[ "$pin" =~ ^[0-9]{4,6}$ ]] || { echo "PIN inválido."; exit 1; }
read -r -p "Porta do servidor [8080]: " porta; porta="${porta:-8080}"
read -r -p "Arquivo de licença (.lic) enviado pela empresa: " licenca
[ -f "$licenca" ] || { echo "Arquivo de licença não encontrado."; exit 1; }
mkdir -p config atualizacoes
cp "$licenca" config/licenca.lic
umask 077
cat > .env <<ENV
BUFFET_DB_SENHA=$(LC_ALL=C tr -dc 'A-Za-z0-9' < /dev/urandom | head -c 24)
BUFFET_SENHA_INSTALACAO=$senha
BUFFET_PIN_INICIAL=$pin
BUFFET_PORTA=$porta
ENV
echo "Pronto. Suba com: docker compose -f $(pwd)/docker-compose.yml up -d --build"
