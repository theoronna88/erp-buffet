# Instalação no restaurante (Windows)

Manual do técnico. Duas peças:

- **Servidor**: uma máquina fixa no rack, com SSD e nobreak, ligada o tempo todo. Todos os terminais dependem dela.
- **Terminais**: os PCs da balança, do caixa e da gerência. O aplicativo é o mesmo em todos.

Evite que o PC do caixa seja também o servidor: se o operador desligar ou travar essa máquina, todos os terminais param.

## 1. Onde conseguir os instaladores

Os instaladores são gerados pelo GitHub Actions (workflow **Instaladores**): em *Actions → Instaladores → Run workflow*, ou a cada tag `v*`. No fim da execução, baixe o artefato `instaladores`. Ele traz dois arquivos:

| Arquivo | Para quê |
|---------|----------|
| `ErpBuffet-Servidor-<versão>.zip` | Assistente de instalação do servidor, com PostgreSQL e Java embutidos (não precisa de internet no cliente) |
| `ErpBuffet-Terminal-<versão>.exe` | Instalador do aplicativo do terminal, com Java embutido |

## 2. Preparar a máquina do servidor

1. **Nome fixo** da máquina, curto e sem espaços, por exemplo `BUFFET-SERVIDOR` (Configurações → Sistema → Sobre → Renomear este PC). Os terminais vão se conectar por esse nome.
2. **IP fixo** ou reservado no roteador (reserva DHCP). O nome continua sendo o que os terminais usam; o IP fixo evita surpresa se a rede não resolver nomes.
3. **Plano de energia sem suspensão** (Opções de energia → nunca suspender).
4. **Windows Update**: horário ativo cobrindo o funcionamento do restaurante, para não reiniciar no almoço.
5. **Antivírus**: excluir a pasta `C:\ProgramData\ErpBuffet\banco` da verificação em tempo real.

## 3. Instalar o servidor

1. Extraia o `.zip` **inteiro** numa pasta (por exemplo, a Área de Trabalho). A pasta `pacote` precisa ficar ao lado do `InstaladorErpBuffet.exe`.
2. Execute `InstaladorErpBuffet.exe` e confirme o aviso do Windows (o instalador precisa de administrador; se abrir sem, ele pede sozinho).
3. Responda:

   | Pergunta | O que pôr |
   |----------|-----------|
   | Nome do restaurante | Como aparece para o cliente |
   | Porta do servidor | `8080`, a menos que já esteja em uso |
   | Senha de instalação | Uma senha **sua** (técnico), com 8 caracteres ou mais e sem espaços. É pedida em cada terminal novo. A gerência não precisa dela |
   | PIN do Administrador | 4 a 6 dígitos. É o primeiro acesso ao sistema (Gerente e Suporte) |
   | Licença | O arquivo `.lic` enviado pela empresa. O assistente confere a assinatura e a validade e mostra restaurante, terminais e validade na confirmação |
   | Backup diário | Dois horários (padrão 15:30 e 23:30) e por quantos dias guardar (padrão 30) |

4. Confira o resumo e clique em **Instalar**. O assistente:
   - verifica se é administrador e se a porta está livre;
   - copia o PostgreSQL e o servidor para `C:\Program Files\ErpBuffet`;
   - cria o banco em `C:\ProgramData\ErpBuffet\banco`, aceitando conexões **só desta máquina**, com senhas geradas que ninguém precisa saber, e o registra como serviço **ErpBuffetBanco**;
   - grava a configuração em `C:\ProgramData\ErpBuffet\servidor\servidor.properties`, legível só por administradores;
   - registra o servidor como serviço **ErpBuffetServidor**. Ele inicia sozinho com a máquina, depois do banco, e reinicia sozinho se cair;
   - espera o servidor responder. A primeira subida cria as tabelas e o Administrador e leva até um minuto;
   - libera a porta no Firewall do Windows (regra **ERP Buffet - Servidor**);
   - agenda o backup (Tarefas Agendadas → **ERP Buffet**) e faz um primeiro backup para conferir.
5. No fim, **anote o nome do servidor, a porta e a senha de instalação**. A senha não fica gravada em nenhum arquivo legível.

Se algum passo falhar, o assistente para e mostra o motivo. O registro completo fica em `C:\ProgramData\ErpBuffet\instalador.log`. Para não apagar dados, ele não reinstala por cima de um banco que já existe.

### Onde fica cada coisa

| Pasta | Conteúdo |
|-------|----------|
| `C:\Program Files\ErpBuffet\pgsql` | PostgreSQL |
| `C:\Program Files\ErpBuffet\servidor` | Servidor (jar, Java próprio, `ErpBuffetServidor.exe/.xml` do serviço) |
| `C:\Program Files\ErpBuffet\scripts` | `backup.cmd` e `restaurar.cmd` |
| `C:\ProgramData\ErpBuffet\banco` | Dados do PostgreSQL |
| `C:\ProgramData\ErpBuffet\servidor` | `servidor.properties`, `instalacao.txt` e `logs\` |
| `C:\ProgramData\ErpBuffet\backup` | Backups `buffet-AAAAMMDD-HHMM.dump` e `backup.log` |

## 4. Instalar cada terminal

1. Execute `ErpBuffet-Terminal-<versão>.exe` (com administrador) e siga o instalador. Ele cria o atalho **ERP Buffet** na Área de Trabalho e no menu Iniciar.
2. Abra o **ERP Buffet**. Na primeira vez aparece **Instalação do terminal**:
   - **Nome do servidor**: o nome anotado (ex.: `BUFFET-SERVIDOR`). Se a porta não for 8080, use `BUFFET-SERVIDOR:9090`;
   - **Senha de instalação**: a sua;
   - **Nome do terminal**: como ele vai aparecer na gerência (ex.: `Caixa 1`, `Balança 1`).
3. Para **substituir um PC** que quebrou, marque *Esta máquina substitui um terminal existente* e escolha o terminal: a máquina nova herda nome, impressoras e balança.
4. Entre com o PIN do Administrador. Em **Operadores e papéis**, troque o PIN do Administrador e cadastre os operadores.
5. Com o PIN de Suporte, em **Terminais e hardware**: configure a balança e as impressoras de cada terminal e confira com **Testar hardware**.

O aplicativo também pode ser instalado **no próprio servidor**, com o nome `localhost`, para o suporte configurar tudo dali por acesso remoto.

## 5. Conferir a comunicação

Faça nesta ordem, parando no primeiro que falhar:

1. **No servidor**: abra `http://localhost:8080/actuator/health` no navegador. Deve aparecer `"status":"UP"`. Se não aparecer, veja *Serviços do Windows* (os dois serviços **ERP Buffet** em execução) e os logs em `C:\ProgramData\ErpBuffet\servidor\logs`.
2. **No terminal, pelo nome**: abra `http://BUFFET-SERVIDOR:8080/actuator/health` no navegador.
   - Se funcionar pelo **IP** (`http://192.168.x.y:8080/...`) e não pelo **nome**, o problema é de resolução de nomes. Os dois PCs precisam estar na mesma rede, e a rede do Windows precisa estar como **Privada** nos dois. Se ainda assim não resolver, cadastre o nome no DNS do roteador ou use o IP fixo no pareamento.
   - Se não funcionar nem pelo IP: confira a regra **ERP Buffet - Servidor** no firewall e se há outro firewall ou antivírus bloqueando a porta.
3. **Pareamento**: com o navegador funcionando, o pareamento do passo 4 funciona.
4. **Tempo real**: com dois terminais abertos, lance uma pesagem num e veja a comanda aparecer no caixa do outro em menos de 1 segundo.
5. **Queda**: pare o serviço **ErpBuffetServidor** (Serviços do Windows). Os terminais mostram *Servidor indisponível — reconectando…*. Inicie o serviço de novo: eles voltam sozinhos.
6. **Reinício**: reinicie a máquina do servidor e confira que os dois serviços sobem sozinhos e os terminais reconectam.

### Impressora térmica e gaveta

As térmicas ESC/POS (Epson, Elgin, Bematech, Daruma e compatíveis) recebem os comprovantes direto do terminal, sem passar pela fila de impressão do Windows. Há dois jeitos de ligar:

- **Rede (IP fixo)**: cadastre como *Térmica de rede*, com o IP e a porta **9100**. Dê à impressora um IP fixo (pelo menu dela ou reservando no roteador). Vários caixas podem usar a mesma: quando ela está ocupada com outro caixa, o terminal tenta de novo por até 10 segundos.
- **USB**: instale o driver do fabricante no modo **porta serial virtual (COM)**. A impressora aparece em *Gerenciador de Dispositivos → Portas (COM e LPT)*, por exemplo `COM4`. Cadastre como *Térmica USB-serial*, escolha o terminal onde ela está ligada e a porta: a lista mostra as portas que aquele PC encontrou ao conectar (abra o terminal depois de ligar a impressora). A velocidade (baud) é a do driver; em porta virtual USB qualquer valor costuma funcionar, e o padrão é 9600.

Em ambos: **colunas** 48 para papel de 80 mm (42 em alguns modelos) e 32 para 58 mm; marque *Cortar papel* se a impressora tem guilhotina e *Tem gaveta* se a gaveta está ligada nela. Depois, no terminal do caixa, aponte o **comprovante** e a **gaveta** para ela.

Confira com **Testar hardware** → *Imprimir teste* (sai uma página em cada térmica do terminal) e *Abrir gaveta*. Se falhar, o motivo aparece na barra de baixo e no log do terminal (`%PROGRAMDATA%\ErpBuffet\logs`):

| Mensagem | O que ver |
|----------|-----------|
| *não respondeu: desligada, sem papel, fora da rede ou ocupada* | Impressora ligada? O IP responde a `ping` do caixa? O IP mudou (imprima a página de configuração da impressora)? |
| *não foi possível abrir a porta COMx* | Cabo USB, impressora ligada, a porta ainda é a mesma no Gerenciador de Dispositivos, nenhum outro programa usando a porta |
| *a porta COMx não existe neste computador* | O driver não criou a porta: reinstale no modo serial virtual, ou a impressora está cadastrada no terminal errado |
| Acentos trocados por símbolos | A impressora não está com a página de código PC850 como padrão; ajuste pelo utilitário do fabricante |

O modo de impressão vale para todos os terminais e fica no `servidor.properties`: `buffet.impressao.modo=REAL` (impressoras de verdade, padrão das instalações novas) ou `SIMULADA` (grava as impressões em arquivos, para treinamento). Em instalações anteriores a esta versão a linha não existe e vale `SIMULADA`: acrescente `buffet.impressao.modo=REAL` e reinicie o serviço **ErpBuffetServidor**. Os terminais recebem a mudança sozinhos.

### O servidor mudou de nome ou de porta

Não é preciso reinstalar nem parear de novo. No terminal, enquanto aparece *Servidor indisponível — reconectando…*, clique em **O servidor mudou de nome? (técnico)**, informe o nome novo (com `:porta` se não for 8080) e a senha de instalação. O terminal confere no servidor novo, grava o endereço e reinicia o aplicativo.

## 6. Backup e restauração

- O backup roda nos horários escolhidos e grava `C:\ProgramData\ErpBuffet\backup\buffet-AAAAMMDD-HHMM.dump`. Arquivos mais velhos que o prazo são apagados sozinhos. Cada execução deixa uma linha em `backup.log`.
- Inclua a pasta `backup` na rotina de cópia externa do cliente (nuvem ou disco externo). Um backup que só existe no servidor não protege contra a perda do servidor.
- Backup manual: execute `C:\Program Files\ErpBuffet\scripts\backup.cmd` como administrador.
- **Restaurar**: como administrador, execute `restaurar.cmd "C:\ProgramData\ErpBuffet\backup\buffet-AAAAMMDD-HHMM.dump"`. O script para o servidor, substitui todos os dados pelos do arquivo (pede confirmação) e inicia o servidor de novo.
- **Máquina nova**: instale o servidor normalmente, copie o `.dump` para ela e restaure.

## 7. Atualizar o servidor

Execute a versão nova do instalador na mesma máquina. Ele reconhece a instalação e só troca o programa do servidor: banco, configuração e backups ficam. O servidor fica parado por cerca de um minuto, e os terminais reconectam sozinhos.

**Os terminais se atualizam sozinhos.** O `.zip` do servidor traz o instalador do terminal da mesma versão, que o assistente publica no servidor (`C:\ProgramData\ErpBuffet\atualizacoes`). Cada build do workflow **Instaladores** tem versão própria (`1.0.<número do run>`). Um terminal com versão mais antiga que a do instalador publicado, ao conectar, mostra *Atualizando este terminal…*, baixa o instalador do servidor, executa e fecha; não é preciso ir a cada máquina. Terminal e servidor precisam ter a mesma versão principal e secundária (1.0.x com 1.0.y): um terminal de outra linha só volta a funcionar depois de atualizado. Se a publicação falhar (arquivo antigo preso pelo antivírus), o assistente avisa, o servidor sobe normalmente e os terminais são atualizados à mão. Se o Windows pedir confirmação de administrador, confirme. Se o servidor não tiver o instalador, o terminal mostra que precisa ser atualizado e pede o técnico.

## 8. Problemas comuns

| Sintoma | O que ver |
|---------|-----------|
| O instalador diz que a porta está em uso | Outro programa usa a 8080: escolha outra porta (ex.: 8090) e use `NOME:8090` nos terminais |
| "Já existe um banco" | Há uma instalação anterior em `C:\ProgramData\ErpBuffet\banco`. Se for para recomeçar do zero, faça backup e remova a pasta antes |
| O servidor não respondeu | Veja `C:\ProgramData\ErpBuffet\servidor\logs\servidor.log` e o log do serviço na mesma pasta |
| Terminal: senha de instalação incorreta | Depois de 5 erros seguidos, a máquina fica bloqueada por 5 minutos |
| Terminal: limite da licença | Revogue um terminal que não é mais usado (Terminais e hardware) ou peça uma licença com mais terminais |
| Terminais bloqueados: licença | A licença venceu. Instale a renovada pela própria tela de bloqueio (**Instalar licença…**, com o PIN do Suporte ou do Gerente) |

## 9. Servidor em Linux (Docker Compose)

Alternativa ao Windows para quem administra por SSH. O mesmo servidor, com PostgreSQL e backup em contêineres, voltando sozinhos após reinício. Precisa de Docker com o plugin Compose.

```bash
git clone … erp-buffet && cd erp-buffet
./mvnw -q -DskipTests package                  # gera o jar do servidor
infra/linux/preparar.sh                        # senha de instalação, PIN, porta e licença; gera o .env com a senha do banco
docker compose -f infra/linux/docker-compose.yml up -d --build
curl localhost:8080/actuator/health
```

- O banco não expõe porta: só o servidor fala com ele, pela rede interna do Compose.
- Backups no volume `backup`, nos horários de `BUFFET_BACKUP_HORARIOS` (padrão `15:30 23:30`), guardados por `BUFFET_BACKUP_DIAS` (padrão 30). Para copiar para fora: `docker compose -f infra/linux/docker-compose.yml cp backup:/backup ./copia-backup`.
- Restaurar: `infra/linux/restaurar.sh buffet-AAAAMMDD-HHMM.dump`.
- Atualizações dos terminais: coloque o `ErpBuffet-Terminal-<versão>.exe` em `infra/linux/atualizacoes/`.
- Nome na rede: instale o Avahi e use `nome-do-servidor.local` nos terminais, ou cadastre o nome no DNS do roteador (seção 14.1 do plano).

## 10. HTTPS (opcional)

Por padrão a comunicação é HTTP na rede local do restaurante. Para cifrar:

1. Gere um certificado para o nome do servidor (da CA da empresa, ou autoassinado):
   `keytool -genkeypair -alias buffet -keyalg EC -storetype PKCS12 -keystore buffet.p12 -validity 3650 -dname "CN=BUFFET-SERVIDOR" -ext "SAN=dns:BUFFET-SERVIDOR"`
2. No `servidor.properties` (ou no `.env` do Linux, como variáveis `SERVER_SSL_*`):
   ```properties
   server.ssl.enabled=true
   server.ssl.key-store=C:/ProgramData/ErpBuffet/servidor/buffet.p12
   server.ssl.key-store-password=...
   ```
   e reinicie o serviço **ErpBuffetServidor**.
3. Em cada terminal, se o certificado for autoassinado, importe-o em *Autoridades de Certificação Raiz Confiáveis* do Windows. O aplicativo confia nos certificados do Windows.
4. Nos terminais já pareados, troque o endereço para `https://BUFFET-SERVIDOR:8080` pela tela de reconexão (**O servidor mudou de nome?**). Nos novos, informe `https://…` no pareamento.

