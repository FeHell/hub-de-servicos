# Backend do Hub de Serviços

Monólito modular em Java 21, Spring Boot 3.2.4 e Maven. Em `br.com.hubdeservicos`, as camadas `controller`, `repository`, `service`, `entity` e `dto` têm subpacotes por funcionalidade, como `controller.administracao` e `entity.usuario`. Configurações, exceções, bootstrap, provedores e tipos compartilhados ficam em `config`, `exception`, `bootstrap`, `provider` e `common`. A classe principal fica no pacote raiz para o escaneamento do Spring. Os testes seguem as camadas correspondentes e as suítes transversais ficam em `persistencia`. As entidades terminam com `Entity` e mantêm mapeamentos explícitos de tabelas e colunas. As migrações ficam em `src/main/resources/db/migration`.

## Ambientes

| Perfil | Banco | API e autenticação |
| --- | --- | --- |
| `local` | `DATABASE_URL` opcional. Padrão `jdbc:postgresql://127.0.0.1:5432/hub_de_servicos` | Backend em `127.0.0.1:8080`. Permite HTTP local. Gera um par RSA temporário quando os arquivos de chave não são fornecidos. |
| `homologacao` | `DATABASE_URL` obrigatória. Use a instância de homologação com o banco `hub_de_servicos`. | Use emissor HTTPS e um par RSA da homologação. O cookie de renovação exige HTTPS. |
| `producao` | `DATABASE_URL` obrigatória. Use a instância de produção com o banco `hub_de_servicos`. | Use emissor HTTPS e um par RSA da produção. O cookie de renovação exige HTTPS. |

Em todos os ambientes, forneça `DATABASE_USERNAME` e `DATABASE_PASSWORD` por configuração externa. A URL JDBC deve conter o host e o nome do banco. O datasource e o Liquibase verificam o nome `hub_de_servicos`. Hikari, Liquibase e Hibernate usam o schema `public`, inclusive para as tabelas de controle do Liquibase. O Liquibase verifica o schema da sessão e aplica os changesets pendentes. O Hibernate valida o schema com `ddl-auto: validate`.

Em homologação e produção, defina `HUB_AUTENTICACAO_EMISSOR`, `HUB_AUTENTICACAO_CHAVEPRIVADA` e `HUB_AUTENTICACAO_CHAVEPUBLICA`. Informe a URL HTTPS do ambiente e os caminhos dos arquivos PEM. Use um par RSA correspondente de pelo menos 2048 bits, com chave privada PKCS#8 e pública X.509. Mantenha os arquivos de chave e as credenciais fora do repositório. A chave temporária do perfil local perde a validade ao reiniciar o processo.

Defina `HUB_ADMINISTRACAO_APLICACAOID` com o UUID da aplicação administrativa provisionada no respectivo ambiente. O mesmo valor deve ser usado no bootstrap e na inicialização normal.

## Desenvolvimento local

Em uma instância PostgreSQL de desenvolvimento, use uma conta com permissão para criar o banco e indique um papel existente destinado ao Hub. Esse papel deverá poder aplicar as migrações e acessar o schema da aplicação. Com `PGHOST`, `PGPORT`, `PGUSER` e `DATABASE_USERNAME` configurados para a instância e os papéis escolhidos, execute uma vez:

```sh
createdb -O "$DATABASE_USERNAME" hub_de_servicos
```

No zsh, com a conta do Hub configurada em `DATABASE_USERNAME`, informe a senha e confirme o destino por uma consulta de leitura:

```zsh
read -rs 'DATABASE_PASSWORD?Senha do PostgreSQL: '
printf '\n'
export DATABASE_USERNAME DATABASE_PASSWORD
export DATABASE_URL='jdbc:postgresql://127.0.0.1:5432/hub_de_servicos'
PGPASSWORD="$DATABASE_PASSWORD" PGOPTIONS='-c default_transaction_read_only=on' \
  psql -X -w -h 127.0.0.1 -p 5432 -U "$DATABASE_USERNAME" -d hub_de_servicos \
  -Atc 'select current_database(), current_schema()'
```

Quando o resultado for `hub_de_servicos|public`, inicie o backend para aplicar as migrações:

```sh
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

No Eclipse, importe `hub-de-servicos-backend` como projeto Maven. Use a classe `br.com.hubdeservicos.HubDeServicosApplication` e configure `SPRING_PROFILES_ACTIVE=local` e as mesmas variáveis na execução.

### Aplicação pelo Liquibase CLI

Depois de conferir o schema de destino, consulte as tabelas existentes e os registros de `public.databasechangelog`, se a tabela de controle existir. Se houver tabelas do Hub sem o histórico correspondente, confronte o catálogo com os changesets antes de aplicar a migração. A partir deste diretório, com `DATABASE_USERNAME` e `DATABASE_PASSWORD` definidos no terminal local, o fluxo para o destino local é:

```sh
export LIQUIBASE_COMMAND_URL='jdbc:postgresql://127.0.0.1:5432/hub_de_servicos?currentSchema=public'
export LIQUIBASE_COMMAND_USERNAME="$DATABASE_USERNAME"
export LIQUIBASE_COMMAND_PASSWORD="$DATABASE_PASSWORD"
export LIQUIBASE_COMMAND_CHANGELOG_FILE='db/migration/db.changelog-master.xml'
export LIQUIBASE_COMMAND_DEFAULT_SCHEMA_NAME=public
export LIQUIBASE_LIQUIBASE_SCHEMA_NAME=public
export LIQUIBASE_SEARCH_PATH=src/main/resources
export LIQUIBASE_ANALYTICS_ENABLED=false
liquibase validate
liquibase update-sql
```

Depois de conferir a prévia, execute `liquibase update`. Para validar pelo Hibernate com as mesmas credenciais e o perfil `local`, execute `mvn spring-boot:run -Dspring-boot.run.profiles=local -Dspring-boot.run.arguments=--spring.liquibase.enabled=false`. Essa inicialização aplica `ddl-auto: validate` ao schema instalado.

### Reversão de migrações

O changeset `2-tokens-integridade-cadeia` acrescenta o índice único de raiz por família e o check de autorreferência. Sua reversão remove esses dois objetos e conserva todas as linhas. Se houver registros incompatíveis, a aplicação do changeset falha e a transação reverte a alteração. Investigue os registros antes de decidir como tratá-los.

Os rollbacks históricos de criação de tabela removem as respectivas tabelas e seus dados, inclusive o histórico de auditoria. O rollback de `2-usuario-aplicacao-ativo` remove a coluna `ativo`. Reaplicar esse changeset preenche os vínculos existentes com `true`, perdendo o estado inativo anterior. O rollback de `2-usuario-indices` conserva os registros, mas remove a proteção contra login e e-mail duplicados sem distinção de caixa.

O changeset `1-permissoes-diretas-plataforma` não tem rollback suportado. Ele cria a tabela de concessões, cadastra ou atualiza permissões e pode copiar vínculos legados. Uma reversão completa precisa de restauração de backup ou de uma migração corretiva que considere os dados existentes. Use a prévia do Liquibase para inspecionar o SQL antes de qualquer reversão.

## Primeiro administrador

Depois das migrações, encerre a primeira execução local e rode o bootstrap no mesmo terminal que tem as variáveis do banco. Informe um login, um e-mail e uma senha com pelo menos 12 caracteres e até 72 bytes em UTF-8:

```zsh
export HUB_ADMINISTRACAO_APLICACAOID="$(uuidgen | tr '[:upper:]' '[:lower:]')"
(
  set -e
  read -r 'HUB_BOOTSTRAP_LOGIN?Login do primeiro administrador: ' </dev/tty
  read -r 'HUB_BOOTSTRAP_EMAIL?E-mail do primeiro administrador: ' </dev/tty
  read -rs 'HUB_BOOTSTRAP_SENHA?Senha do primeiro administrador: ' </dev/tty
  printf '\n'
  export HUB_BOOTSTRAP_LOGIN HUB_BOOTSTRAP_EMAIL HUB_BOOTSTRAP_SENHA
  mvn spring-boot:run -Dspring-boot.run.profiles=local,bootstrap-admin
)
```

Guarde o valor de `HUB_ADMINISTRACAO_APLICACAOID` na configuração do ambiente e reutilize-o nas próximas execuções. O bootstrap cria a aplicação reservada `hub-de-servicos-admin` e a primeira conta. Ele recusa repetir a inicialização para uma conta ou aplicação existente. Em ambientes publicados, combine `bootstrap-admin` com o perfil do próprio ambiente.

Reinicie o backend no perfil `local` e entre pelo frontend. Para chamadas manuais, use `POST /api/v1/aplicacoes/hub-de-servicos-admin/autenticacao/login` e informe o access token em **Authorize** no [Swagger UI local](http://127.0.0.1:8080/swagger-ui/index.html).

## Contrato de autenticação

O prefixo é `/api/v1/aplicacoes/{slug}/autenticacao`.

| Método e rota | Credencial | Resultado |
| --- | --- | --- |
| `POST /login` | JSON com `login` e `senha` | Access token e refresh token |
| `POST /renovar` | JSON com `tokenAtualizacao` | Novo par de tokens |
| `GET /eu` | `Authorization: Bearer <tokenAcesso>` | Identidade na aplicação |
| `GET /permissoes` | `Authorization: Bearer <tokenAcesso>` | Lista de códigos de permissão efetivos |
| `POST /logout` | `Authorization: Bearer <tokenAcesso>` | Sessão revogada, HTTP 204 |

O login usa BCrypt com custo 12 e aceita senhas de até 72 bytes UTF-8. Requer usuário ativo, aplicação ativa e vínculo. A resposta de login e renovação contém `tokenAcesso`, `tokenAtualizacao` e `expiracaoTokenAcesso`.

Para aplicações públicas, envie as credenciais do usuário no login e o refresh token na renovação. Para aplicações confidenciais, envie também `X-Client-Secret` a partir do servidor consumidor. Gere esse segredo com 32 bytes aleatórios codificados em Base64URL sem padding. Em configuração externa do Spring Boot, associe o UUID da aplicação ao SHA-256 hexadecimal do texto do segredo sob `hub.autenticacao.clientes-confidenciais`. Use TLS no ambiente publicado e limite tentativas de login no gateway antes de expor a API.

Consumidores podem buscar a chave pública em `GET /.well-known/jwks.json`. Valide o emissor esperado, a audiência com o slug da aplicação e o algoritmo RS256. Nas rotas protegidas do Hub, a consulta à sessão aplica a revogação imediatamente. Um consumidor que valida o JWT localmente observa sua validade até a expiração.

O navegador usa as rotas `/navegador/login`, `/navegador/renovar` e `/navegador/logout` sob o mesmo prefixo. Envie `X-Sessao-Navegador: 1` na mesma origem. Login e renovação retornam o access token em JSON e entregam a credencial de renovação em um cookie `HttpOnly` e `SameSite=Strict`.

O access token dura até cinco minutos. A sessão expira em até 30 dias, com limite de sete dias sem renovação. A cada renovação, substitua o refresh token anterior pelo recebido. Se um refresh token já consumido for reapresentado no contexto correto, a plataforma revoga a família e exige novo login.

## Autorização por aplicação

O endpoint `GET /permissoes` valida a sessão e a aplicação do access token. O backend consulta os perfis ativos do usuário naquela aplicação e inclui apenas permissões ativas habilitadas para ela. O resultado contém códigos ordenados e sem duplicatas. Um usuário vinculado sem permissões recebe `[]`.

Use `@PreAuthorize("@autorizacao.temPermissao(authentication, #slug, 'CODIGO_DA_OPERACAO')")` em métodos protegidos chamados por outros beans. O método deve receber o slug da aplicação sobre a qual atua e usar um código de permissão definido pela operação. O backend consulta o estado atual a cada verificação e nega com HTTP 403 quando uma operação protegida exige uma permissão ausente.

## Rotas e escopos administrativos

| Prefixo | Permissão | Operações |
| --- | --- | --- |
| `/api/v1/admin` | `PLATAFORMA_ADMINISTRAR` na aplicação reservada configurada | Cadastrar, consultar e atualizar aplicações, usuários e permissões, alterar senhas, habilitar permissões nas aplicações e consultar a auditoria global |
| `/api/v1/aplicacoes/{slug}/admin` | `APLICACAO_ADMINISTRAR` na aplicação da sessão ou administrador da plataforma | Gerenciar perfis, permissões dos perfis, vínculos dos usuários e suas atribuições, revogar sessões e consultar auditoria da aplicação |

As listagens paginadas usam `pagina` a partir de zero e `tamanho` entre 1 e 100. O retorno contém `itens`, `pagina`, `tamanho` e `total`. As requisições administrativas aparecem no Swagger com os contratos JSON.

Para delegar a administração local, habilite `APLICACAO_ADMINISTRAR` na aplicação, atribua essa permissão a um perfil ativo e atribua o perfil a um usuário vinculado. As mudanças de senha revogam as sessões do usuário. Ao desvincular um usuário, a API revoga suas sessões na aplicação, remove as atribuições de perfil daquele vínculo e preserva o histórico. Reativar o vínculo permite um novo login com os perfis que forem atribuídos novamente.

### Permissões da plataforma

O catálogo reutiliza a tabela `permissao`. O campo `nome_plataforma` identifica as permissões que podem ser atribuídas diretamente pela tabela `usuario_permissao_plataforma`. A migração cadastra `PLATAFORMA_ADMINISTRAR`, `PLATAFORMA_VISITANTE` e `PLATAFORMA_ANALISTA`. O changeset histórico mantém a consulta ao slug `plataforma-admin` para preservar seu checksum. Em um banco novo, a consulta não encontra registros e o bootstrap concede o acesso à aplicação `hub-de-servicos-admin`. As demais aplicações usam seus vínculos e perfis.

- `GET /api/v1/admin/permissoes-plataforma` retorna o catálogo com identificador, código, nome, descrição e status.
- `POST /api/v1/admin/permissoes-plataforma` registra uma nova opção. Envie `codigo` com prefixo `PLATAFORMA_`, `nome` e, opcionalmente, `descricao`. A tela carrega as opções do catálogo.
- `POST /api/v1/admin/usuarios` e `PUT /api/v1/admin/usuarios/{id}` recebem e retornam a lista `permissoesPlataforma`. No PUT, omitir o campo preserva as atribuições. Enviar `[]` remove todas as atribuições, respeitando a proteção do último administrador ativo.
- `GET /api/v1/admin/usuarios/{id}` retorna `permissoesPlataforma` com as atribuições e `permissoes` com os acessos efetivos.
- `GET /api/v1/aplicacoes/hub-de-servicos-admin/autenticacao/permissoes` retorna as permissões diretas ativas da conta autenticada. A primeira atribuição ativa cria o vínculo técnico para login. A remoção das atribuições preserva vínculos existentes.

A classificação de visitante ou analista fica disponível na sessão. A autorização das operações administrativas continua exigindo `PLATAFORMA_ADMINISTRAR`. As concessões de perfis antigos da aplicação reservada permanecem no histórico, e o backend consulta as atribuições diretas para decidir o acesso à plataforma.

## Configuração de serviços externos

### HTML/CSS to Image

Em **Configurações → Sistema → HTML/CSS to Image**, preencha o API ID e a API Key do ambiente desejado, ative o serviço e salve. O [painel de chaves](https://htmlcsstoimage.com/dashboard/api-keys) permite configurar as [permissões do HCTI](https://docs.htmlcsstoimage.com/getting-started/using-the-api/api-keys/). A geração de banners usa `images:create` e a consulta de consumo usa `usage:read`. Uma chave vazia na edição conserva o segredo já criptografado. Os dois ambientes começam desativados e seguem o `DEV_MODE` global. Não é necessário configurar argumentos no Eclipse.

O botão **Testar conexão e consultar créditos** usa `GET /api/v1/admin/configuracoes/servicos/HTML_CSS_TO_IMAGE/{ambiente}/creditos` com DEV ou PROD. A consulta usa as credenciais salvas naquele ambiente sem trocar o ambiente global. O backend precisa de acesso HTTPS a `hcti.io`. O teste de conexão faz somente `GET /v1/usage` e não verifica a permissão de gerar imagens.

O [histórico de uso do HCTI](https://docs.htmlcsstoimage.com/management-api/usage/) fornece o consumo do ciclo em UTC. A cota é opcional e deve ser atualizada ao trocar o plano. O saldo estimado é a diferença entre a cota informada e o consumo, com mínimo zero. Sem ciclo vigente ou sem cota, o saldo fica indisponível. Chaves da mesma organização compartilham os créditos.

### Proteção das credenciais

As credenciais externas são configuradas em **Configurações → Sistema**. O painel administrativo mantém o ambiente global DEV/PROD e os dados da Stone/Pagar.me. A chave mestra `HUB_CONFIGURACAO_CHAVE_MESTRA` deve ter 32 bytes aleatórios codificados em Base64, permanecer estável entre reinicializações e réplicas do mesmo ambiente e ser mantida fora do repositório e do banco. Credenciais sensíveis são protegidas com AES-256-GCM; a auditoria guarda somente o serviço, a configuração, o operador e a aplicação.

A autorização das rotas exige `PLATAFORMA_ADMINISTRAR` na aplicação reservada.

| Método e rota | Resultado |
| --- | --- |
| `GET /api/v1/admin/configuracoes/dev-mode` | Consulta o ambiente ativo. |
| `PUT /api/v1/admin/configuracoes/dev-mode` | Atualiza o ambiente global DEV/PROD. |
| `GET /api/v1/admin/configuracoes/monitor-servicos` | Consulta a ativação persistida do monitor de serviços contratados (`{"ativo":false}` no seed). |
| `PUT /api/v1/admin/configuracoes/monitor-servicos` | Atualiza `MONITOR_SERVICOS_ATIVO` em `configuracao_sistema`; o monitor lê o valor a cada ciclo (10s), sem reiniciar o backend. |
| `GET /api/v1/admin/configuracoes/servicos` | Lista serviços e metadados de configuração. |
| `GET /api/v1/admin/configuracoes/servicos/{servico}` | Consulta configurações do serviço. A resposta usa `Cache-Control: no-store`. |
| `PUT /api/v1/admin/configuracoes/servicos/{servico}` | Atualiza os valores enviados no objeto `valores`. Campos secretos vazios preservam os valores existentes. |

### Firebase Cloud Messaging para Android

Em **Configurações → Sistema → Firebase Cloud Messaging (Android)**, informe o ID do projeto Firebase e a preferência de envio em DEV e PROD. O ID deve corresponder ao projeto usado pelo app Android no ambiente. O changeset `6-configuracao-firebase-android` preenche DEV com `hub-servicos-99932` e deixa PROD sem ID. A preferência inicia desativada nos dois ambientes e exige um ID válido para ser ativada.

As opções ficam em `configuracao_sistema` e são administradas por `GET` e `PUT /api/v1/admin/configuracoes/servicos/FIREBASE_ANDROID`. O backend usa o projeto, a ativação e a chave JSON da conta de serviço do ambiente selecionado em `DEV_MODE`. Em **Configurações → Sistema → Firebase Cloud Messaging (Android)**, selecione o JSON de serviço do mesmo projeto. A credencial é criptografada com AES-256-GCM antes de ser armazenada; a consulta administrativa retorna somente se ela está cadastrada. Guarde o arquivo original fora do repositório e não use `google-services.json` como credencial de servidor. Se a credencial não estiver cadastrada, o backend ainda pode usar Application Default Credentials, por exemplo no Google Cloud.

### Marketing e envio de push

O changeset `7-marketing-campanhas-push` cria `instalacao_push`, `mensagem_marketing` e `disparo_push`. O painel **Marketing → Notificações push** permite pesquisar mensagens por texto/público, editar conteúdo já enviado e iniciar novos disparos. Cada envio salva um retrato independente do título, texto e público para preservar o histórico.

As rotas administrativas sob `/api/v1/admin/marketing/mensagens` permitem listar, criar, consultar, atualizar e consultar o histórico paginado de disparos. Elas exigem `PLATAFORMA_ADMINISTRAR`. O envio imediato é `POST /api/v1/admin/marketing/mensagens/{id}/disparos`; o resultado distingue envio aceito, parcial, falha e público sem destinatários. “Aceito” representa a resposta do FCM, não a confirmação de exibição no aparelho.

O app registra o token da instalação autenticada com `PUT /api/v1/app/notificacoes/fcm` e corpo `{"token":"<token FCM>"}`. Ao sair, tenta desativá-lo com `DELETE` na mesma rota e o mesmo corpo antes de revogar a sessão. A tabela mantém vários tokens por usuário, evita tokens duplicados e não expõe o token à área administrativa. **Todos** seleciona instalações Android ativas de contas e vínculos de app ativos; **Empresas** e **Trabalhadores** aplicam adicionalmente as concessões de perfil correspondentes.

O backend divide os destinatários em lotes FCM de até 500 tokens e desativa tokens que o provedor identifica como não registrados. Até as instalações autenticadas se registrarem, o painel informa que não há destinatários. O envio depende da ativação Firebase no ambiente e de uma credencial de conta de serviço cadastrada ou ADC disponível no servidor.

O changeset `8-notificacao-push-por-usuario` cria `notificacao_push` (1 linha por disparo e usuário destinatário) e `entrega_push` (1 linha por disparo e instalação, com os estados `PENDENTE`, `ACEITO` e `FALHOU`). As linhas são persistidas antes da chamada ao FCM; após a resposta, cada entrega recebe o identificador da mensagem do provedor ou o código do erro, sem copiar o token. Uma notificação aparece na caixa de entrada do app somente quando pelo menos uma entrega foi aceita. O app consulta suas notificações com `GET /api/v1/app/notificacoes` (paginação `pagina`/`tamanho`, título e conteúdo do retrato do disparo) e marca a leitura com `PUT /api/v1/app/notificacoes/{id}/leitura`, de forma idempotente e somente para o dono. Não há backfill de disparos anteriores a esse changeset, e o disparo continua síncrono, sem nova tentativa automática: uma entrega permanece `PENDENTE` se o processo cair entre o envio e o registro do resultado.

No console do Eclipse, o backend registra o início e o resultado de cada disparo, incluindo número do lote, público e contagens de destinatários/aceitos/falhas. Também registra ausência de destinatários e falhas de configuração ou do FCM; nesses erros, imprime a exceção, a causa raiz e o stack trace. Os logs não incluem tokens, título ou conteúdo da mensagem.

## Cadastro e sessão do aplicativo

O changeset `2-aplicacao-app-publica` insere `hub-de-servicos-app` na tabela `aplicacao`. O cadastro cria uma conta em `usuario` e um vínculo ativo em `usuario_aplicacao`, na mesma transação. O campo obrigatório `login` recebe um identificador interno. O e-mail é a credencial de identificação do aplicativo e deve ser único sem distinção de caixa. A senha tem pelo menos 12 caracteres e no máximo 72 bytes em UTF-8. O cadastro não exige telefone, documento ou escolha de perfil.

| Rota sob `/api/v1/app/autenticacao` | Entrada | Saída |
| --- | --- | --- |
| `POST /cadastro` | `email` e `senha` | 201 com `id` e `email`. |
| `POST /login` | `email` e `senha` | 200 com `tokenAcesso`, `tokenAtualizacao`, `expiracaoTokenAcesso` e `usuario` com `id` e `email`. |
| `POST /renovar` | `tokenAtualizacao` | 200 com o novo par de tokens e a expiração do access token. |
| `GET /eu` | Bearer do aplicativo | 200 com `id` e `email`. |
| `POST /logout` | Bearer do aplicativo | 204 após revogar a sessão. |

As sessões usam o mesmo JWT, prazos, rotação e revogação das demais aplicações do Hub. O acesso exige vínculo com `hub-de-servicos-app`. As rotas administrativas continuam usando sua própria aplicação. Dados inválidos retornam 400. Conflito no cadastro retorna 409 sem ecoar o e-mail. Login inválido retorna 401 com resposta comum para senha incorreta e conta inexistente.

O backend limita o cadastro a 5 tentativas por IP por minuto e o login a 30 tentativas por IP e 10 por e-mail por minuto. A resposta de limite é 429. Os contadores ficam na memória de cada instância e usam o endereço remoto observado pelo backend. Em implantação com proxy ou múltiplas réplicas, aplique também limites compartilhados no gateway para essas rotas usando o IP do cliente validado pelo próprio gateway.

## Conclusão cadastral e telefone

As rotas sob `/api/v1/app/perfil` exigem o Bearer da aplicação móvel e operam sempre sobre a conta da sessão.

| Método e rota relativa | Corpo | Retorno |
| --- | --- | --- |
| GET `/` | — | `id`, `email`, `nome`, `telefone`, `pendencias` |
| PUT `/` | `nome` e/ou `telefone` | Cadastro atualizado. Campo omitido ou nulo preserva o valor e texto vazio limpa o campo. |

O telefone é opcional e não requer confirmação por SMS. Quando informado, o telefone brasileiro é normalizado para `+55` seguido de DDD e número; a restrição `uk_usuario_telefone` impede duplicidade. As pendências do cadastro progressivo incluem nome e telefone quando esses dados ainda não foram informados, sem condicionar o login.

Os endpoints administrativos de criação e edição aceitam `telefone` opcional. Enviar texto vazio na edição remove o telefone. Os códigos `PLATAFORMA_EMPRESA` e `PLATAFORMA_TRABALHADOR` são concessões independentes no catálogo existente e não equivalem à aprovação documental.

## Pagamento de divulgação por PIX

A cobrança PIX exige o papel Empresa e usa a conta e o recebedor do ambiente global `DEV_MODE`. O backend recalcula o total a partir dos parâmetros de divulgação persistidos; valores enviados pelo app não definem o preço. A resposta fica somente em cache privado (`Cache-Control: no-store`).

| Método e rota | Corpo | Resultado |
| --- | --- | --- |
| `PUT /api/v1/app/perfil` | `documentoPagador` opcional; vazio limpa, preenchido deve conter CPF/CNPJ numérico válido | Persiste o documento no cadastro `usuario` e devolve o valor em dígitos. |
| `POST /api/v1/app/anuncios/pagamentos/pix` | `idempotencia`, `vagas`, `vagasPersonalizadas`, `jornadas`, `push`, `datasPush`, `banner`, `periodosBanner` e `inicioBanner`; não recebe documento | Lê e valida o CPF/CNPJ do perfil autenticado, cria ou recupera a cobrança e devolve `id`, `status`, `totalCentavos`, `moeda`, `qrCode`, `qrCodeUrl`, `expiraEm`, `mensagem` e `atualizadoEm`. |
| `GET /api/v1/app/anuncios/pagamentos/pix/{id}` | — | Consulta a cobrança do próprio usuário e da própria aplicação. Se ela ainda estiver aberta e já tiver pedido no Pagar.me, atualiza o status antes de responder. |
| `GET /api/v1/app/anuncios/pagamentos/pix/{id}/qrcode` | — | Entrega a imagem PIX sem cache. Confere usuário/aplicação e ambiente global e consulta a URL Pagar.me armazenada usando a chave secreta exclusivamente no backend. |
| `POST /api/v1/app/anuncios/pagamentos/pix/{id}/cancelar` | — | Solicita o cancelamento do PIX aberto e confirma consultando diretamente `/charges/{charge_id}`; relê o pedido enquanto a cobrança ainda parecer aberta. A troca para cartão não depende do resultado desse melhor esforço: se o PIX ficar pendente, a Pagar.me o expira conforme o prazo configurado. Se já tiver sido pago, responde `PAGO`. |
| `POST /api/v1/webhooks/pagar-me/pix` | Evento enviado pelo Pagar.me | Rota pública. O corpo é usado apenas para localizar a cobrança; o status é sempre confirmado por uma nova consulta ao pedido com a chave secreta. Retorna 204. Falhas transitórias do provedor retornam 503 para permitir a retentativa. |

Os estados locais são `PROCESSANDO`, `PENDENTE`, `PAGO`, `RECUSADO`, `EXPIRADO`, `ESTORNADO`, `ERRO`, `CANCELADO` e `INDETERMINADO`. A cobrança fica aberta por uma hora. Cada nova chave de idempotência cria uma cobrança PIX independente, mesmo com um PIX anterior pendente. Repetir a chave com o mesmo conteúdo recupera a cobrança correspondente e reutilizá-la com conteúdo diferente retorna 409. Ao registrar um novo PIX ou pagamento com cartão, o backend tenta cancelar em segundo plano o último PIX aberto do mesmo usuário, aplicação e ambiente. Se o cancelamento falhar, a Pagar.me cuida da expiração. Um pagamento com cartão já enviado e ainda sem resultado definitivo continua impedindo outra cobrança.

O CPF/CNPJ é persistido somente no cadastro do usuário (`usuario.documento_pagador`), não na tabela de cobranças; o dado não é registrado em log. A cobrança PIX busca o documento salvo no perfil e o envia à Pagar.me. O QR Code, o código copia e cola, a URL, a expiração e os identificadores de pedido, cobrança e transação ficam em `pagamento_anuncio_pix`. O split envia 100% ao `recipientMaster` do ambiente selecionado, como no cartão. O simulador PIX do Pagar.me não aceita split; a validação local usa o cliente mockado e a cobrança real deve ser conferida em DEV.
O changeset `20261213-pagamento-anuncio-pix` cria a tabela, a restrição de status, a unicidade de idempotência por usuário/aplicação e os índices de consulta por usuário, pedido e cobrança.
O changeset `20261215-usuario-documento-pagador` adiciona ao perfil o CPF/CNPJ opcional usado para montar o customer do PIX.

## Oportunidades de trabalho e serviços contratados

O changeset `20261215-oportunidade-servicos-contratados` cria `oportunidade_trabalho`, `oportunidade_vaga`, `oportunidade_jornada` e `servico_contratado`. Cada contratação confirmada gera uma nova oportunidade com o snapshot das vagas e da localização da vaga do perfil no momento da confirmação, as jornadas informadas e um serviço contratado por envio de push (`PUSH`, um por data de disparo) e por período pago de banner (`BANNER`, um por período de `horasPorPeriodoBanner`). A oportunidade é a fonte única dos dados do anúncio; os serviços guardam valor, agendamento, situação de pagamento e situação de execução. O serviço referencia o pagamento por cartão ou PIX por duas chaves estrangeiras opcionais, com restrição de exatamente uma preenchida.

Os pedidos de cartão (`POST /api/v1/app/anuncios/pagamentos`) e PIX (`POST /api/v1/app/anuncios/pagamentos/pix`) recebem `jornadas`, obrigatório com 1 a 31 itens sem nulos. Cada jornada tem `modalidade` (`DATA_ESPECIFICA` ou `INTERVALO_DATAS`), `dataInicio`, `dataFim`, `horaInicio` e `horaFim`. Na data específica, `dataFim` e `horaFim` são opcionais; no intervalo de datas, ambos são obrigatórios e os mesmos horários valem para todos os dias do intervalo. `dataFim` deve ser igual ou posterior a `dataInicio`; `horaFim` deve ser diferente de `horaInicio` e, se menor, a jornada termina no dia seguinte. O início não pode estar no passado considerando `America/Sao_Paulo` truncado ao minuto. Jornadas idênticas na mesma contratação são rejeitadas; sobreposições parciais são permitidas. As jornadas são independentes de `datasPush` e do início do banner, participam do hash canônico de idempotência e do snapshot `dados_anuncio`.

No cartão, a oportunidade, suas vagas, jornadas e serviços são gravados somente na mesma transação que confirma o pagamento como `PAGO`. No PIX, a oportunidade é gravada já na geração do QR Code, na mesma transação do registro do pagamento, com os serviços `PENDENTE`; a confirmação posterior por consulta ou webhook os promove a `PAGO` na transação da atualização de situação. Pagamentos PIX não confirmados (`EXPIRADO`, `CANCELADO`, `RECUSADO`, `ERRO`) mantêm os serviços `PENDENTE` no histórico. A gravação e a confirmação são idempotentes por pagamento, bloqueiam o usuário durante a gravação e sofrem rollback se a soma dos serviços divergir do valor pago. Pagamentos `PAGO` anteriores a esta atividade não possuem `jornadas` no snapshot e não geram contratação retroativa; snapshot legado sem jornadas continua sem materializar oportunidade. O changeset `20261217-servico-contratado-pagamento-pendente` amplia a constraint `ck_servico_contratado_situacao_pagamento` para `PENDENTE`, `PAGO` e `ESTORNADO`.

| Método e rota | Resultado |
| --- | --- |
| `GET /api/v1/app/oportunidades` | Lista as oportunidades do usuário autenticado na aplicação, com identificador, data de criação, vagas, rótulo da localização e quantidade de serviços. Exige papel Empresa ativo. `Cache-Control: no-store`. |
| `GET /api/v1/app/oportunidades/{id}` | Detalhe da oportunidade do próprio usuário e da própria aplicação, com vagas, localização, jornadas e serviços com pagamento (forma, identificador e status). Retorna 404 para oportunidade de outra conta. `Cache-Control: no-store`. |
| `GET /api/v1/admin/marketing/oportunidades` | Pesquisa paginada administrativa (`pagina`, `tamanho` de 1 a 100) com filtros opcionais `empresa` (nome, login ou e-mail), `vaga`, `tipoServico`, `situacaoExecucao`, `modalidade`, `criadoDe` e `criadoAte` (datas inclusivas em `America/Sao_Paulo`). Ordena por criação decrescente. A situação de execução agregada retorna `MISTA` quando os serviços divergem. |
| `GET /api/v1/admin/marketing/oportunidades/{id}` | Detalhe administrativo completo: empresa, aplicação, vagas, localização, jornadas, serviços e dados persistidos do pagamento por cartão ou PIX, incluindo QR Code e código copia e cola do PIX. Não expõe `dados_anuncio` bruto nem segredos. |
| `POST /api/v1/admin/marketing/oportunidades/{id}/estorno` | Estorna o pagamento vinculado quando ele está `PAGO`, via `DELETE /charges/{id}` da Pagar.me Core v5 no ambiente global `DEV_MODE`, e retorna o detalhe com pagamento e serviços `ESTORNADO`. Retorna 409 para pagamento não `PAGO` ou ambiente divergente do global (sem chamar o provedor) e 502 se o provedor não confirmar o estorno. |

As rotas administrativas de oportunidades exigem `PLATAFORMA_ADMINISTRAR` na aplicação administrativa configurada e respondem com `Cache-Control: no-store`. A listagem administrativa usa carregamento em lote por página e filtros de tabelas filhas por `exists`. O estorno resolve a cobrança do provedor (persistida no PIX; obtida pelo pedido no cartão), exige a confirmação `canceled`/`refunded`/`pending_refund` antes de marcar pagamento e serviços como `ESTORNADO` e nunca troca o `DEV_MODE` global.

## Testes

`mvn clean verify` compila, executa os testes que independem de PostgreSQL e gera o JAR executável em `target/`. Para executar as suítes de integração, use uma instância de teste com o banco `hub_de_servicos` já migrado e exporte `DATABASE_USERNAME`, `DATABASE_PASSWORD` e `TESTE_DATABASE_URL` com a conexão JDBC da instância de teste:

```sh
TESTE_PERSISTENCIA_POSTGRES=true TESTE_AUTENTICACAO_POSTGRES=true \
  TESTE_ADMINISTRACAO_POSTGRES=true TESTE_APP_POSTGRES=true mvn verify
```

`TESTE_POSTGRES_SCHEMA` permite indicar um schema de teste já migrado. O padrão é `public`. As suítes gravam registros temporários e a sequência de auditoria pode avançar. Elas verificam persistência, autenticação, renovação concorrente, logout, isolamento e operações administrativas.

## Preferências cadastrais do aplicativo

As rotas abaixo exigem sessão do aplicativo. O usuário é identificado pela sessão.

| Rota | Comportamento |
| --- | --- |
| `GET /api/v1/app/perfil` | Inclui papéis selecionados, remuneração pretendida, último município identificado e a localização da vaga salva, quando houver. |
| `PUT /api/v1/app/perfil` | Aceita `remuneracao` com `valorHora` e `valorDiaria`, decimais em reais enviados como texto no formato `"25.00"`. A omissão do objeto preserva os valores e campos vazios no objeto removem os respectivos valores. A edição exige o papel Trabalhador selecionado. |
| `PUT /api/v1/app/perfil/papeis/{papel}` | `papel` aceita `EMPRESA` ou `TRABALHADOR`. Envie `{"selecionado":true}` ou `{"selecionado":false}`. Os papéis são independentes e correspondem às concessões diretas Empresa e Trabalhador da Área Administrativa. |
| `PUT /api/v1/app/perfil/localizacao` | Recebe `cidade` e `estado` (UF ou nome), identifica o município no catálogo e registra o código IBGE e o instante da observação. Retorna HTTP 422 se o município for desconhecido. Use `confirmada: true` somente após confirmação explícita para substituir uma escolha manual. |
| `GET /api/v1/app/perfil/municipios?nome=...` | Pesquisa por nome no catálogo do IBGE, sem distinguir acentos, com até 25 resultados. |
| `PUT /api/v1/app/perfil/localizacao/manual` | Recebe `codigoIbge` e persiste a escolha no mesmo campo de município, com a origem manual. |
| `PUT /api/v1/app/perfil/localizacao-vaga` | Recebe `latitude` (entre -90 e 90), `longitude` (entre -180 e 180) e `rotulo` (até 200 caracteres). Persiste o ponto escolhido no mapa e o instante da atualização na própria conta e devolve o cadastro com `localizacaoVaga`. Exige o papel Empresa selecionado; sem ele retorna 409. |

A `localizacaoVaga` do cadastro traz `latitude`, `longitude`, `rotulo` e `atualizadoEm`. O aplicativo usa esses valores para reabrir o mapa e exibir o resumo na Home depois de entrar novamente. O `rotulo` é normalizado (espaços repetidos são reduzidos e as pontas são removidas) e não pode ficar em branco. O changeset `1-usuario-localizacao-vaga` mantém as quatro colunas nulas até a primeira gravação e impede estados parciais por restrição `CHECK`.

O catálogo versionado `municipios-ibge.csv` foi extraído da [API de Localidades do IBGE](https://servicodados.ibge.gov.br/api/v1/localidades/municipios) em 14/11/2026. Use um novo changeset para futuras atualizações do catálogo. A API recebe os nomes já resolvidos no Android e não armazena coordenadas do município; a localização da vaga é um campo separado no usuário.

O changeset de unificação preserva as concessões administrativas e agrega as seleções positivas antigas do aplicativo. Depois da migration, reinicie o backend para que a execução passe a consultar apenas `usuario_permissao_plataforma`.

O [planejamento de notificações de oportunidades](docs/planejamento-notificacoes-push.md) documenta também etapas futuras, como preferências de público e canais adicionais.

### Monitor de serviços contratados

O [monitor de oportunidades](../.agents/.specs/2026-12-17-monitor-servicos-contratados/spec.md) inicia com o Spring e consulta a fila no PostgreSQL. O log de inicialização mostra os tipos habilitados e limites. O processador `BANNER` prepara a imagem após a confirmação persistida do pagamento. O processador `PUSH` envia as notificações no horário contratado. O perfil de bootstrap administrativo não agenda tarefas. A migration `20261217-monitor-servicos-contratados` adiciona o município à oportunidade, os controles de reserva e recuperação, um índice parcial da fila e um vínculo único da mensagem automática com o serviço. A ativação é a configuração persistida `MONITOR_SERVICOS_ATIVO` em `configuracao_sistema` (seed `false`, changeset `20261217-monitor-servicos-ativo`), controlada em **Configurações → Sistema → Monitor de serviços contratados** e relida a cada ciclo — ligar/desligar no painel não exige reiniciar o backend nem argumentos de execução. As demais propriedades abaixo são operacionais (intervalo/limites) e continuam via configuração do Spring.

| Propriedade do backend | Padrão | Uso |
| --- | --- | --- |
| `hub.monitor.intervalo-ms` | `10000` | Espera após cada ciclo |
| `hub.monitor.atraso-inicial-ms` | `0` | Espera antes do primeiro ciclo |
| `hub.monitor.limite-ciclo` | `50` | Serviços por ciclo, de 1 a 1000 |
| `hub.monitor.paralelismo` | `5` | Execuções em paralelo por instância, de 1 a 20 |
| `hub.monitor.duracao-reserva` | `5m` | Prazo renovado a cada lote |
| `hub.monitor.tolerancia` | `30m` | Atraso máximo, limitado também pela validade da jornada |
| `hub.monitor.max-tentativas` | `4` | Tentativas por serviço, de 1 a 4 |

Para novas contratações com push, a empresa precisa de município definido na Home. A oportunidade mantém uma cópia do código IBGE do perfil no momento da contratação. A localização livre do mapa não determina o município. Oportunidades antigas sem esse vínculo não geram disparos automáticos. O público considera o município atual e o papel ativo dos trabalhadores no app, excluindo o contratante. O pagamento precisa estar confirmado no mesmo ambiente global usado pelo Firebase.

Cada serviço de push tem um disparo próprio. O disparador envia lotes de até 500 tokens por chamada do SDK, com TTL limitado ao prazo restante. Uma falha temporária permite nova tentativa após 30 s, 1 min e 5 min, com mínimo de um minuto para cota. Somente as entregas pendentes ou de erro temporário são elegíveis na retomada. Uma entrega com resultado desconhecido após interrupção recebe `RESULTADO_INDETERMINADO` e exige revisão. Para os pushes, a entrada na caixa do app continua dependendo de um aceite do FCM.

Para diagnóstico, consultar `situacao_execucao`, `tentativas`, `reserva_ate`, `proxima_tentativa_em` e `motivo_execucao` em `servico_contratado`. O histórico de disparos automáticos pode ser localizado pelo vínculo `mensagem_marketing.id_servico_contratado` e fica separado das campanhas editáveis do painel.

### Banners pagos na Home do trabalhador

Ative o **Monitor de serviços contratados** e o **HTML/CSS to Image** para o ambiente global em **Configurações → Sistema**. O monitor considera cartão e Pix pagos no mesmo ambiente, com pelo menos um período de banner vigente ou futuro. O changeset `20261217-banner-oportunidade` adiciona a marca de envio `banner_solicitado_em` e a URL `banner_url` em `oportunidade_trabalho`. Todos os períodos da oportunidade reutilizam a imagem.

O monitor grava a marca antes do `POST /v1/image` ao HCTI, faz a chamada fora da transação e registra o resultado em uma segunda transação. Em HTTP 429, repete a tentativa com espera limitada. Em caso de resposta perdida, confira o histórico do provedor antes de reprocessar em **Marketing → Oportunidades**. A nova tentativa pode consumir um crédito de imagem e preserva o pagamento original.

O endpoint autenticado `GET /api/v1/app/home/banners` retorna a hora do servidor e as oportunidades preparadas e vigentes da aplicação. Todos os trabalhadores, inclusive os de perfil duplo, podem ver anúncios de terceiros, independentemente do município. A Home retira os itens vencidos localmente. Mudanças posteriores de status e novos anúncios aparecem na próxima entrada. Consulte a [especificação](../.agents/.specs/2026-12-17-23-46-banners-pagos/spec.md).

O changeset `20261218-notificacao-banner` permite que uma linha de `notificacao_push` represente um disparo ou uma oportunidade de banner. Na primeira exibição, o Android chama `PUT /api/v1/app/home/banners/{id}/visualizacao`. O backend verifica novamente o trabalhador, a aplicação, o pagamento, o ambiente e a vigência. Uma restrição única protege o aviso por usuário, aplicação e oportunidade. A primeira exibição fica em `visualizada_em`, enquanto a abertura da gaveta segue usando `lida_em`. O aviso de banner não cria disparo FCM nem requer token de dispositivo. O histórico da gaveta fica separado por ambiente para banners.

## Ambiente global e credenciamento empresarial

`DEV_MODE` é a configuração global em `configuracao_sistema`. Os endpoints administrativos `GET` e `PUT /api/v1/admin/configuracoes/dev-mode` usam o contrato `{"devMode":true}`. O valor inicial é `true`. O backend consulta esse valor a cada resolução de ambiente. Os perfis do Spring Boot continuam controlando a execução e a infraestrutura.

A Stone tem quatro configurações por ambiente: `accountId`, `publicKey`, `secretKey` e `recipientMaster`, sob `stone.dev.*` e `stone.prod.*`. O resolvedor usa apenas o ambiente indicado por `DEV_MODE` e rejeita configuração incompleta. A chave Stone legada fica inativa e preservada no banco. A futura autenticação Basic no backend usa a chave secreta do ambiente com senha vazia. O componente atual monta somente os cabeçalhos.

A leitura administrativa `GET /api/v1/admin/configuracoes/servicos/STONE` é restrita à administração da plataforma e devolve as duas SecretKeys integralmente com `Cache-Control: no-store`. O `PUT` mantém a chave existente se o campo vier vazio. A consulta e a alteração do detalhe do serviço e a prévia do payload exigem HTTPS. HTTP é aceito apenas em loopback no perfil `local`. Em implantação com proxy reverso, configure o backend para reconhecer HTTPS somente a partir do proxy confiável e impeça acessos que o contornem.

O aplicativo com papel Empresa ou Trabalhador consulta seu rascunho em `GET /api/v1/app/credenciamentos/STONE`, cria com `POST` e substitui com `PUT`. A modalidade `INDIVIDUAL` usa `pessoaFisica`. A modalidade `CORPORATION` usa `empresa` e `representante`. As duas modalidades usam `contaBancaria`. Agência, conta e dígitos são texto. Há um rascunho por conta e provedor. O JSON legado de PJ continua legível. Os campos antigos `faturamento` e `renda` continuam distintos de `faturamentoAnual` e `rendaMensal`.

- `DELETE /api/v1/app/credenciamentos/STONE` exclui o formulário do usuário autenticado. Informe `X-Credenciamento-Id` e `X-Versao-Credenciamento` do último GET como condições de concorrência. Um formulário sem integração é removido fisicamente. Com histórico de integração, o conteúdo editável é apagado e `excluido_em` invalida o formulário. Tentativas e diagnósticos permanecem protegidos. A consulta volta a retornar 404 e o próximo POST gera outro UUID. Uma tentativa externa anterior inconclusiva ou já criada pode exigir reconciliação ou suporte antes de permitir outro envio com o mesmo documento.
- `GET /api/v1/app/credenciamentos/STONE/completude` verifica o rascunho salvo.
- `POST /api/v1/app/credenciamentos/STONE/validacao` verifica os dados enviados sem salvar.
- `GET /api/v1/admin/credenciamentos/{id}/payload?unidadeMonetaria=REAIS|CENTAVOS` monta a prévia local, restrita à administração. Retorna o ambiente e o payload, sem credenciais. Pendências retornam 422.
- `GET /api/v1/app/credenciamentos/STONE/recebedor` retorna a situação do próprio trabalhador no ambiente selecionado.
- `POST /api/v1/app/credenciamentos/STONE/recebedor` recebe `{ambiente, dados}` de um trabalhador PF. O backend verifica se o ambiente confirmado coincide com `DEV_MODE`, valida os dados e chama `POST https://api.pagar.me/core/v5/recipients` com a SecretKey do ambiente em HTTP Basic (`Base64 UTF-8(SecretKey + ":")`) e renda em centavos. O PJ permanece no fluxo de rascunho e prévia.
- `POST /api/v1/app/credenciamentos/STONE/recebedor/reenvio` recebe `{ambiente, versao, tentativa}` e usa exclusivamente o cadastro salvo. Os campos `podeReenviar`, `emProcessamento`, `envioAceito` e `tentativa` orientam a interface. A versão e a referência da tentativa são verificadas com bloqueio no banco antes da chamada externa.
- `POST /api/v1/app/credenciamentos/STONE/recebedor/consulta` busca o resultado sem criar outro recebedor. Quando não há ID associado, procura o `code` do Hub nas primeiras três páginas da listagem da conta. Se a busca não localizar o código, a situação permanece pendente e o suporte pode consultar a conta junto à Pagar.me. Uma resposta `404` ou vazio durante a consulta não autoriza novo envio.
- `GET /api/v1/admin/credenciamentos/tentativas/{tentativa}/diagnostico` consulta a captura de erro HTTP pelo UUID da tentativa. A rota requer administrador da plataforma e usa `Cache-Control: no-store`. Mostra o status HTTP, IDs de rastreio em formatos aceitos, códigos e trechos selecionados do provedor. O corpo original de até 32 KiB fica cifrado no banco e é reservado à análise operacional protegida. A captura não inclui headers de autenticação nem o payload enviado. Tentativas anteriores à implantação dessa captura não têm corpo a recuperar pelo Hub.

O armazenamento cadastral continua cifrado em `credenciamento_empresarial.dados_protegidos`. A tentativa é confirmada na tabela `credenciamento_recebedor_externo` antes da chamada externa. A tabela separa ambientes, protege a referência do CPF com HMAC e impede duplicidade por provedor, ambiente e documento. O mesmo credenciamento usa uma referência `code` estável. Um timeout, HTTP 412 ou outra resposta inconclusiva exige reconciliação antes de liberar outro envio. Uma recusa de validação documentada ou de autenticação sem recebedor associado permite uma nova tentativa explícita. Com recebedor associado, a situação e os dados enviados anteriormente determinam se os campos podem ser atualizados. A recusa definitiva da Stone precisa ser tratada com o suporte. O ID é persistido quando a resposta indica uma criação confirmada. `registration` e `affiliation` indicam que a criação ocorreu e a análise ainda pode estar pendente. As declarações do representante ficam sujeitas à verificação do QSA antes de uma submissão futura.


## Estilo Java e planejamento

Tipos de transporte são Beans com sufixo `Bean`, getters/setters explícitos e montagem em etapas. VOs usam `VO`, preservando imutabilidade quando exigida por identidade, segurança ou hashing. Entidades, configurações Spring e injeção de dependências mantêm as convenções próprias. Não compor objetos novos no retorno ou nos argumentos de outro construtor. A organização deve preservar JSON, validações, igualdade e comportamento dos serviços.

As solicitações são documentadas em `.agents/.specs/aaaa-mm-dd-hh-mm-breve-descricao/`, com um documento principal de mesmo identificador e os arquivos `spec.md`, `plan.md` e `tasks.md`. Executar somente após aprovação explícita e comprovar cada tarefa antes de marcá-la. Consulte `.agents/AGENTS.md` e o planejamento aprovado para as exceções nominais.
