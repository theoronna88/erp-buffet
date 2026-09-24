# Como subir e testar o ERP Buffet (desenvolvimento)

Tudo roda na sua máquina: um PostgreSQL no Docker, o servidor e quantos terminais você quiser. Não precisa de balança nem de impressora: a balança é simulada e as impressões viram arquivos.

## 1. Pré-requisitos

- Java 25 (`java -version`)
- Docker em execução (para o PostgreSQL)

## 2. Subir o banco e o servidor

Na raiz do repositório:

```bash
docker compose -f infra/docker-compose.dev.yml up -d --wait
./mvnw -q install -DskipTests
./mvnw -pl buffet-servidor spring-boot:run -Dspring-boot.run.profiles=dev
```

O perfil `dev` cria os dados de exemplo na primeira subida. Deixe esse terminal aberto; o servidor fica em `http://localhost:8080` (confira em `http://localhost:8080/actuator/health`).

## 3. Abrir os terminais

Cada terminal é uma janela JavaFX. Abra cada um num shell separado, a partir da raiz do repositório:

```bash
./mvnw -pl buffet-terminal exec:java -Dexec.args="--config=terminal-dev-1.properties"   # Balança
./mvnw -pl buffet-terminal exec:java -Dexec.args="--config=terminal-dev-2.properties"   # Caixa
./mvnw -pl buffet-terminal exec:java -Dexec.args="--config=terminal-dev-3.properties"   # Gerência
```

Os três já estão pareados (não passam pela tela de instalação). O aplicativo é o mesmo nos três; o que muda é o hardware configurado para cada um e o que cada operador pode ver.

## 4. Operadores (PIN)

| PIN | Operador | Vê |
|-----|----------|----|
| 1111 | Bruna (Balança) | Pesagem |
| 2222 | Carlos (Caixa) | Caixa |
| 3333 | Gabriela (Gerente) | Tudo, menos terminais e hardware (autoriza cancelamentos, descontos, sangrias e o fechamento de caixa que não bateu) |
| 4444 | Sérgio (Suporte, o técnico) | Relatórios, operadores, terminais e hardware |
| 5555 | Cida (Cozinha) | Produção do dia e sobras por cuba |

## 5. Roteiro de teste: o fluxo central

**Terminal 1 (Balança), PIN 1111** — abre direto na Pesagem.

1. A balança simulada coloca e retira pratos sozinha, com pesos sorteados (180 g a 1,05 kg). O peso aparece ao vivo.
2. Digite um número de comanda (ex.: `42`) e Enter: é como passar o cartão no leitor.
3. Quando o prato estabilizar, a pesagem é lançada sozinha: mensagem verde com peso e valor, e o ticket vai para a impressora da balança (ver seção 7). A comanda é limpa: o próximo prato exige ler a comanda de novo.
4. O mesmo prato parado não é lançado duas vezes; só depois de a balança voltar a zero.
5. Se o prato estabilizar antes de você digitar a comanda, a pesagem fica esperando e é lançada quando você digitar.
6. Os botões à direita lançam bebidas e sobremesas na comanda informada.

**Terminal 2 (Caixa), PIN 2222** — abre direto no Caixa.

1. Abra o caixa com o fundo de troco (se já estiver aberto de testes anteriores, siga em frente).
2. A comanda pesada no terminal 1 aparece na lista "Comandas abertas" em até 1 segundo. Clique nela ou digite o número.
3. Pague com uma ou mais formas: digite o valor e use **F1** Dinheiro, **F2** Crédito, **F3** Débito, **F4** Pix, **F5** Voucher. Em dinheiro, digite o valor recebido; o troco é calculado.
4. Opcional: CPF/CNPJ na nota e "Nota grande" (só ficam gravados; a parte fiscal vem depois).
5. **F12** fecha: o comprovante é "impresso" e, se houve dinheiro, a gaveta "abre". O número da comanda volta a ficar livre.
6. Teste as ações restritas com o operador Caixa: "Cancelar item selecionado", "Desconto…", "Cancelar comanda…" e "Sangria" pedem o PIN de um gerente (3333).
7. "Reabrir comanda…" lista as comandas fechadas nesta sessão de caixa; com o motivo e o PIN do gerente, a comanda volta para a tela, o recebimento é estornado no caixa e o documento fiscal daquela venda fica cancelado. Corrija (por exemplo, troque a forma de pagamento) e feche de novo. Só funciona na mesma sessão de caixa e se o número não tiver sido usado por outra comanda nesse meio-tempo.
8. "Fechar caixa" pede a contagem por forma de pagamento e imprime o relatório esperado × contado.

**Terminal 3 (Gerência), PIN 3333 ou 4444** — menu com os módulos liberados.

- "Terminais e hardware" (só o técnico, PIN 4444): lista os terminais, revoga, e muda balança/impressoras de qualquer terminal; a mudança vale na hora, sem reiniciar o terminal afetado.
- Ainda em "Terminais e hardware", o botão "Testar hardware" pede ao terminal escolhido (que precisa estar aberto) uma página de teste, a abertura da gaveta ou a leitura da balança. O terminal executa na hora e o resultado aparece na barra de baixo. A página de teste simulada cai na pasta da impressora (seção 6) e a abertura da gaveta fica registrada no `gaveta.log`.
- "Cadastros" (PIN 3333): produtos por quilo e unitários, categorias. Produto não se apaga: desative-o e ele some da balança e do caixa.
- "Operadores e papéis": cadastrar operadores (nome, PIN, papéis) e montar papéis. Ninguém concede o que não tem: o gerente não atribui o papel Suporte, não cria papel com permissão do técnico e não altera o técnico (tente: o servidor recusa).
- "Relatórios" (PIN 3333 ou 4444): vendas do período (comandas, total, ticket médio, peso, descontos e cancelamentos), por forma de pagamento, por operador e por hora, e as exceções (itens e comandas cancelados, descontos) com quem autorizou. A aba "Produção e CMV" mostra o custo do dia (produzido menos o reaproveitado), o CMV (custo do dia ÷ faturamento), o desperdício por preparação (kg, R$ e % do produzido) e a comparação produzido × servido × vendido na balança. "Exportar CSV…" gera uma planilha que abre direto no Excel. "Imprimir (A4)" manda para a A4 do terminal: no terminal 3 o PDF simulado cai em `~/.erp-buffet/impressoes/A4 Escritório/`.
- "Aprovações de caixa" (PIN 3333): fechamentos de caixa que não bateram (ver abaixo).
- "Estoque" (PIN 3333): insumos com saldo, estoque mínimo e custo médio. "Entrada…" registra a compra (quantidade e valor pago) e recalcula o custo médio ponderado; "Inventário…" informa a contagem física e o sistema lança o ajuste; "Extrato…" mostra cada movimento com saldo e custo depois dele. Insumo abaixo do mínimo aparece em vermelho.
- O perfil `dev` já traz 7 insumos (com uma entrada cada) e 3 preparações com ficha: arroz branco, feijão e frango assado. São os do dia de teste calculado à mão em `docs/aceite/fase5-dia-de-teste.csv`. Refaça esse dia nas telas (produção e sobras) e compare com a aba "Produção e CMV" dos relatórios.
- "Produção" → "Fichas técnicas" (PIN 3333 edita; a Cozinha, PIN 5555, só consulta): cada preparação (arroz, feijão, frango…) com os insumos de uma receita e quanto ela rende em kg. O custo por kg sai do custo médio atual dos insumos e muda sozinho quando uma entrada muda o custo.
- "Produção" → "Produção do dia" (PIN 5555 ou 3333): escolha a preparação e informe os kg de cada panela ou reposição. Os insumos são baixados do estoque pela ficha (veja o extrato em "Estoque") e o lançamento guarda o custo do momento. Lançamento errado: "Cancelar lançamento…" pede o motivo e o PIN do gerente, e os insumos voltam ao estoque.
- "Produção" → "Sobras por cuba": ao fim do serviço, pese o que voltou de cada cuba e informe se foi descarte (desperdício) ou reaproveitamento (fica para amanhã). A sobra de uma preparação não pode passar do que foi produzido dela no dia.

**Parear um terminal novo (tarefa do técnico)**

1. Abra um terminal apontando para um arquivo que ainda não existe:
   `./mvnw -pl buffet-terminal exec:java -Dexec.args="--config=/tmp/terminal-novo.properties"`
2. Na tela "Instalação do terminal": nome do servidor `localhost` (na loja, o nome do servidor, ex.: `BUFFET-SERVIDOR`), senha de instalação `instalar` (só no perfil `dev`; em produção é definida na instalação do servidor) e o nome do terminal.
3. Para substituir um PC, marque "Esta máquina substitui um terminal existente", clique em "Buscar terminais" e escolha o terminal: o PC novo herda nome e configuração.

**Fechamento de caixa que não bate**

Em "Fechar caixa", informe uma contagem errada numa forma (por exemplo, tudo em dinheiro). Aparece "O caixa não bateu" com o quadro por forma; escreva o que aconteceu e envie para o gerente. O caixa fica aguardando a aprovação e os terminais com o gerente logado recebem um aviso. O gerente decide de dois jeitos:

- no próprio terminal do caixa, com o PIN 3333: aprova (com justificativa) ou corrige a contagem (com parecer);
- de qualquer terminal, no menu "Aprovações de caixa" (PIN 3333): escolhe o fechamento, vê o quadro por forma e o que o operador escreveu, e decide. O terminal do caixa recebe a decisão na hora, imprime o relatório e libera a tela.

**Outros testes úteis**

- **Troca de operador**: botão "Trocar operador" na barra de cima; o login aparece por cima da tela atual.
- **Bloqueio por inatividade**: 5 minutos sem mexer (configurável por terminal em "Terminais e hardware").
- **Queda do servidor**: pare o servidor (Ctrl+C); os terminais mostram "Servidor indisponível — reconectando…" e voltam sozinhos quando ele subir de novo.
- **PIN errado 5 vezes** bloqueia o login daquele terminal por 60 segundos.

## 6. Onde ficam as coisas

- Impressões simuladas: `~/.erp-buffet/impressoes/<nome-da-impressora>/` (no Windows, `%PROGRAMDATA%\ErpBuffet\impressoes`). A "Térmica Caixa" é compartilhada pelos terminais 2 e 3; a gaveta fica registrada em `gaveta.log` na pasta da impressora.
- Logs dos terminais: `~/.erp-buffet/logs/terminal-dev-N.log`.

## 7. Impressoras de exemplo

| Impressora | Tipo | Usada por |
|------------|------|-----------|
| Térmica Caixa | Térmica de rede (127.0.0.1:9100), com gaveta | Terminais 2 e 3: comprovante, ticket e gaveta |
| Térmica Balança (USB) | Térmica USB-serial (COM4 do terminal 1) | Terminal 1: ticket e comprovante |
| A4 Escritório | A4 | Terminais 2 e 3: documento A4 |

## 8. Recomeçar do zero

```bash
docker compose -f infra/docker-compose.dev.yml down -v   # apaga o banco
docker compose -f infra/docker-compose.dev.yml up -d --wait
```

Na próxima subida do servidor com o perfil `dev`, os dados de exemplo são recriados.

## 9. Limitações desta versão

- Balança Toledo Prix 3 e impressora A4 reais ainda não integradas. As térmicas ESC/POS (rede e USB-serial) já funcionam: com uma impressora de verdade, suba o servidor com `-Dspring-boot.run.arguments=--buffet.impressao.modo=REAL` e cadastre-a em "Terminais e hardware" (ver `docs/instalacao.md`, *Impressora térmica e gaveta*). A lista de portas COM é a real do computador de cada terminal.
- Emissão fiscal desativada: cada comanda fechada gera um registro `NAO_EMITIDO`.
