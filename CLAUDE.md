# ERP Buffet

ERP para restaurantes buffet (por quilo): um servidor Spring Boot na rede local e vários terminais JavaFX.

## Plano (arquivos locais, fora do Git)

- `PLANO_ERP_BUFFET1.md`: fonte de verdade (decisões, arquitetura, fases). Leia antes de implementar.
- `ROTEIRO_ETAPAS.md`: fases quebradas em etapas do tamanho de um PR, com o progresso.

Os dois estão no `.gitignore` e não devem ser commitados nem movidos para `docs/`.

## Módulos

| Módulo | Conteúdo |
|--------|----------|
| `buffet-contrato` | DTOs (`record`), enums e códigos de erro compartilhados. Java puro |
| `buffet-licenca` | Licença do restaurante: arquivo assinado (Ed25519), verificação e ferramenta de emissão da empresa (`docs/licencas.md`). Java puro |
| `buffet-hardware` | Balança, impressoras, gaveta: interfaces + implementações reais e simuladas. Java puro |
| `buffet-servidor` | Spring Boot 4.1.1, monólito modular (Spring Modulith), PostgreSQL |
| `buffet-terminal` | Aplicativo JavaFX, cliente puro do servidor |
| `buffet-instalador` | Assistente de instalação do servidor no Windows (JavaFX): PostgreSQL embutido, serviço, firewall, backup. Fora do Windows roda em simulação (`~/erp-instalador-simulacao`) |

Para subir o sistema e testar à mão: `docs/como-testar.md`. Instalação no restaurante (Windows): `docs/instalacao.md`; instaladores gerados pelo workflow **Instaladores** (`.github/workflows/instaladores.yml`, runner Windows).

## Comandos

```bash
./mvnw verify                 # build completo: formatação, testes de unidade e de integração (precisa de Docker)
./mvnw verify -DskipITs       # sem testes de integração
./mvnw spotless:apply         # formata o código (o build falha se não estiver formatado)
./mvnw clean verify           # antes de commitar mudanças no buffet-contrato (evita classes de teste antigas)
infra/aceite/matar-no-fechamento.sh 0.02   # aceite: servidor morto no meio do fechamento não duplica
./mvnw verify -pl buffet-servidor -Dcarga=true -Dit.test=CargaDoAlmocoIT   # aceite: pico do almoço (6 terminais, 600 comandas)

# Servidor em desenvolvimento (PostgreSQL na porta 5442; mude com BUFFET_DB_PORTA)
docker compose -f infra/docker-compose.dev.yml up -d --wait
./mvnw -pl buffet-servidor -am spring-boot:run -Dspring-boot.run.profiles=dev
curl localhost:8080/actuator/health

# Terminal (JavaFX); várias instâncias na mesma máquina com arquivos de configuração diferentes
./mvnw -q install -DskipTests
./mvnw -pl buffet-terminal exec:java -Dexec.args="--config=terminal-dev-1.properties"
```

Perfil `dev` (dados de exemplo; licença não exigida): PINs **1111** Balança, **2222** Caixa, **3333** Gerente, **4444** Suporte, **5555** Cozinha.
Terminais já pareados: `terminal-dev-1.properties` (Balança, balança simulada), `-2` (Caixa), `-3` (Gerência).

Logs do terminal: `~/.erp-buffet/logs/` (Windows: `%PROGRAMDATA%\ErpBuffet\logs`).

## Banco

- Migrações Flyway em `buffet-servidor/src/main/resources/db/migration/<modulo>/`.
- Nome do arquivo: `V<AAAAMMDDHHMM>__<modulo>_<descricao>.sql` (carimbo de data e hora evita colisão de versão entre módulos).
- Tabelas prefixadas pelo módulo (`vendas_comanda`). Exceção: `event_publication*`, do Spring Modulith.
- `ddl-auto=validate`: toda entidade precisa de migração.
- Produção lê o banco de `BUFFET_DB_URL`, `BUFFET_DB_USUARIO` e `BUFFET_DB_SENHA`.

## Convenções

- Java 25, sem Lombok. Termos de domínio em português, sufixos técnicos em inglês (`Controller`, `Repository`, `Test`).
- Testes de unidade terminam em `Test` (Surefire); testes de integração, em `IT` (Failsafe, com Testcontainers).
- Formatação: palantir-java-format via Spotless.
- Tudo que é externo (balança, impressoras, gaveta, fiscal) começa simulado; as integrações reais vêm no fim, uma de cada vez.
- Commits pequenos, Conventional Commits, em português.
