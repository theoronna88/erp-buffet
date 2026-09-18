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
| `buffet-hardware` | Balança, impressoras, gaveta: interfaces + implementações reais e simuladas. Java puro |
| `buffet-servidor` | Spring Boot 4.1.1, monólito modular (Spring Modulith), PostgreSQL |
| `buffet-terminal` | Aplicativo JavaFX, cliente puro do servidor |

## Comandos

```bash
./mvnw verify                 # build completo: formatação, testes de unidade e de integração (precisa de Docker)
./mvnw verify -DskipITs       # sem testes de integração
./mvnw spotless:apply         # formata o código (o build falha se não estiver formatado)
./mvnw -pl buffet-servidor spring-boot:test-run   # sobe o servidor com PostgreSQL via Testcontainers
```

## Convenções

- Java 25, sem Lombok. Termos de domínio em português, sufixos técnicos em inglês (`Controller`, `Repository`, `Test`).
- Testes de unidade terminam em `Test` (Surefire); testes de integração, em `IT` (Failsafe, com Testcontainers).
- Formatação: palantir-java-format via Spotless.
- Tudo que é externo (balança, impressoras, gaveta, fiscal) começa simulado; as integrações reais vêm no fim, uma de cada vez.
- Commits pequenos, Conventional Commits, em português.
