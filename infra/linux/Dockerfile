# Imagem do servidor ERP Buffet (opção Linux, seção 14.1 do plano). Usa o jar já compilado:
#   ./mvnw -q -DskipTests package && docker compose -f infra/linux/docker-compose.yml build
FROM eclipse-temurin:25-jre

RUN apt-get update \
 && apt-get install -y --no-install-recommends curl tzdata \
 && rm -rf /var/lib/apt/lists/* \
 && useradd --system --home /app --shell /usr/sbin/nologin buffet \
 && mkdir -p /app /backup /config /atualizacoes && chown buffet /app

ENV TZ=America/Sao_Paulo
WORKDIR /app
COPY buffet-servidor/target/buffet-servidor-*[0-9T].jar /app/buffet-servidor.jar
USER buffet
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=4 \
  CMD curl -fs http://localhost:8080/actuator/health > /dev/null || exit 1
ENTRYPOINT ["java", "-Xms256m", "-Xmx1g", "-jar", "/app/buffet-servidor.jar"]
