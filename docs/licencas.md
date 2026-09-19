# Licenças (uso interno da empresa)

Cada restaurante recebe um **arquivo de licença** (`.lic`) emitido e assinado pela empresa. Ele define:

- o nome do restaurante;
- o número de terminais ativos, que é a base da mensalidade (`0` = sem limite);
- a validade (último dia de uso normal);
- a carência: dias em que o sistema ainda funciona depois do vencimento, com aviso.

O servidor confere a assinatura com a chave pública embutida no programa. Qualquer alteração no arquivo o invalida, então o cliente não consegue aumentar terminais nem estender a validade.

## O que acontece com o tempo

| Situação | Quando | Efeito |
|----------|--------|--------|
| Válida | até 7 dias antes do vencimento | normal |
| Vencendo | últimos 7 dias | aviso na barra de todos os terminais |
| Em carência | depois do vencimento, pelos dias de carência | aviso com a data em que o sistema para |
| Vencida | depois da carência | **nenhum terminal opera**. Continuam funcionando só o login, a consulta da licença e a instalação de uma licença nova |

Sem licença instalada, o servidor também bloqueia. O perfil `dev` e os testes não exigem licença.

## Chaves (uma vez só)

O par de chaves da empresa foi gerado em 19/09/2026:

- **Chave privada**: `~/erp-buffet-chaves/licenca-chave-privada.txt`, na máquina de desenvolvimento. **Faça cópia segura** (cofre de senhas ou mídia offline). Quem tem esse arquivo emite licenças. Sem ele não dá para renovar nenhuma licença: seria preciso gerar um par novo e atualizar todos os servidores. Ela **nunca** entra no repositório (o `.gitignore` bloqueia `*chave-privada*` e `*.lic`).
- **Chave pública**: `buffet-licenca/src/main/resources/com/suxberger/erp/licenca/chave-publica.txt`, embutida no servidor e no instalador.

## Emitir uma licença

```bash
./mvnw -q install -DskipTests -pl buffet-licenca
./mvnw -q -pl buffet-licenca exec:java -Dexec.args="emitir \
  --chave=$HOME/erp-buffet-chaves/licenca-chave-privada.txt \
  --restaurante='Buffet da Ana' --terminais=4 --valida-ate=2026-10-31 --carencia=5 \
  --saida=$HOME/erp-buffet-chaves/licencas/buffet-da-ana-2026-10.lic"
```

Conferir uma licença: `exec:java -Dexec.args="ver caminho/arquivo.lic"`.

## Instalar no restaurante

- **Instalação nova**: o assistente do servidor pede o arquivo e o confere antes de instalar.
- **Renovação**: em qualquer terminal. Com a licença vencida, a tela de bloqueio tem **Instalar licença…**; antes disso, peça ao técnico. Escolha o arquivo e informe o PIN do Suporte ou do Gerente. Os terminais saem do bloqueio na hora.

## Limitação conhecida

O arquivo não fica preso a uma máquina: a mesma licença instalada em dois restaurantes funcionaria nos dois. A amarração ao servidor (ativação) fica para quando houver um serviço online da empresa.
