#!/usr/bin/env bash
# Gera os instaladores do ERP Buffet para Windows (seção 14 do plano). Roda num Windows com Git Bash, JDK 25
# (jlink/jpackage) e WiX 5 (instalador do terminal); no GitHub Actions, pelo workflow "Instaladores".
#
#   infra/instaladores/empacotar.sh <versao-do-postgresql>     ex.: 17.6-1
#
# Saída em dist/:
#   ErpBuffet-Servidor-<versao>.zip   assistente de instalação + pacote (PostgreSQL, servidor com Java próprio, WinSW)
#   ErpBuffet-Terminal-<versao>.exe   instalador do aplicativo do terminal (Java embutido)
set -euo pipefail

PG_VERSAO="${1:?informe a versão do PostgreSQL, ex.: 17.6-1}"
WINSW_VERSAO="2.12.0"
RAIZ="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$RAIZ"

# Cada build do CI ganha versão própria (BUFFET_VERSAO=1.0.<número do run>): o terminal compara com a do instalador
# publicado no servidor para se atualizar sozinho, e o instalador do Windows troca a versão anterior sem desinstalar.
if [ -n "${BUFFET_VERSAO:-}" ]; then
  ./mvnw -q versions:set -DnewVersion="$BUFFET_VERSAO" -DgenerateBackupPoms=false -DprocessAllModules=true
fi
VERSAO_POM="$(./mvnw -q help:evaluate -Dexpression=project.version -DforceStdout)"
# jpackage aceita só números (1.2.3): 1.0.0-SNAPSHOT vira 1.0.0.
VERSAO_NUMERICA="${VERSAO_POM%%-*}"
TRABALHO="$RAIZ/target/instaladores"
DIST="$RAIZ/dist"
rm -rf "$TRABALHO" "$DIST"
mkdir -p "$TRABALHO" "$DIST"

echo "== Compilando $VERSAO_POM (os testes rodam no CI do Linux)"
# install (não só package): o copy-dependencies de um módulo precisa achar os módulos irmãos no repositório local.
./mvnw -B -q -DskipTests -Dspotless.check.skip=true install
for modulo in buffet-instalador buffet-terminal; do
  ./mvnw -B -q -pl "$modulo" dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/libs
  cp "$modulo"/target/"$modulo"-"$VERSAO_POM".jar "$modulo"/target/libs/
done

# ---------------------------------------------------------------- terminal
echo "== Instalador do terminal (jpackage + WiX)"
# jdk.crypto.mscapi traz o keystore Windows-ROOT (certificados do Windows). Não entra no conjunto padrão do
# jpackage; sem ele, o HttpClient não cria o SSLContext e o terminal não conecta nem por HTTP.
jpackage --type exe \
  --name "ERP Buffet" \
  --app-version "$VERSAO_NUMERICA" \
  --vendor "Suxberger" \
  --description "Terminal do ERP Buffet" \
  --input buffet-terminal/target/libs \
  --main-jar buffet-terminal-"$VERSAO_POM".jar \
  --main-class com.suxberger.erp.terminal.Principal \
  --add-modules java.se,jdk.unsupported,jdk.crypto.mscapi,jdk.localedata,jdk.charsets,jdk.zipfs,jdk.net \
  --java-options "-Djavax.net.ssl.trustStoreType=Windows-ROOT" \
  --win-menu --win-menu-group "ERP Buffet" --win-shortcut --win-dir-chooser \
  --win-upgrade-uuid 6f1c2a52-8e0b-4d3e-9a57-3b8f0e2c41d7 \
  --dest "$TRABALHO/terminal"
mv "$TRABALHO"/terminal/*.exe "$DIST/ErpBuffet-Terminal-$VERSAO_POM.exe"



# ---------------------------------------------------------------- servidor
PACOTE="$TRABALHO/pacote"
mkdir -p "$PACOTE/servidor" "$PACOTE/terminal"
# O servidor publica o instalador do terminal: terminais antigos se atualizam sozinhos.
cp "$DIST/ErpBuffet-Terminal-$VERSAO_POM.exe" "$PACOTE/terminal/"

echo "== Servidor com runtime Java próprio (jlink)"
cp buffet-servidor/target/buffet-servidor-"$VERSAO_POM".jar "$PACOTE/servidor/buffet-servidor.jar"
jlink \
  --add-modules java.se,jdk.unsupported,jdk.management,jdk.naming.dns,jdk.zipfs,jdk.localedata,jdk.charsets \
  --strip-debug --no-header-files --no-man-pages \
  --output "$PACOTE/servidor/runtime"

echo "== PostgreSQL $PG_VERSAO (binários oficiais da EDB)"
curl -fsSL -o "$TRABALHO/pgsql.zip" \
  "https://get.enterprisedb.com/postgresql/postgresql-${PG_VERSAO}-windows-x64-binaries.zip"
unzip -q "$TRABALHO/pgsql.zip" -d "$TRABALHO/pg"
mv "$TRABALHO/pg/pgsql" "$PACOTE/pgsql"
# Só o servidor do banco e as ferramentas de linha de comando: fora pgAdmin, StackBuilder, documentação e símbolos.
rm -rf "$PACOTE/pgsql/pgAdmin 4" "$PACOTE/pgsql/StackBuilder" "$PACOTE/pgsql/doc" "$PACOTE/pgsql/symbols"
test -f "$PACOTE/pgsql/bin/initdb.exe"

echo "== WinSW $WINSW_VERSAO (serviço do Windows)"
curl -fsSL -o "$PACOTE/winsw.exe" \
  "https://github.com/winsw/winsw/releases/download/v${WINSW_VERSAO}/WinSW-x64.exe"

echo "== Assistente de instalação (jpackage)"
jpackage --type app-image \
  --name InstaladorErpBuffet \
  --app-version "$VERSAO_NUMERICA" \
  --vendor "Suxberger" \
  --description "Instalador do servidor ERP Buffet" \
  --input buffet-instalador/target/libs \
  --main-jar buffet-instalador-"$VERSAO_POM".jar \
  --main-class com.suxberger.erp.instalador.Principal \
  --dest "$TRABALHO/app"
# O assistente procura o pacote ao lado do executável.
mv "$PACOTE" "$TRABALHO/app/InstaladorErpBuffet/pacote"
cp infra/instaladores/LEIA-ME.txt "$TRABALHO/app/InstaladorErpBuffet/"
(cd "$TRABALHO/app" && 7z a -tzip -mx=5 "$DIST/ErpBuffet-Servidor-$VERSAO_POM.zip" InstaladorErpBuffet > /dev/null)

ls -la "$DIST"
