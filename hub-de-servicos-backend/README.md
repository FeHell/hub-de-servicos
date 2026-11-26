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

## Envio de SMS

Os módulos internos usam `SmsService.send(SmsSendRequest)`. O serviço lê a configuração ativa `SMS_PROVEDOR_ATIVO` do banco a cada solicitação. O `SmsProviderResolver` reúne os beans `SmsProvider` por código único e escolhe o delegate. O resultado informa aceitação pelo provedor, identificador externo quando houver e código de erro quando aplicável. O serviço não oferece um endpoint HTTP de envio. Evite reenviar automaticamente após timeout, pois o provedor pode ter aceitado a solicitação antes de a conexão falhar.

O changeset `2-configuracao-sms-infobip` troca a seleção de TextBee para Infobip no registro existente. As alterações administrativas registram operador, aplicação e valores anterior e novo na tabela `auditoria`.

### Configurar a Infobip e a Stone

1. Provisionar `HUB_CONFIGURACAO_CHAVE_MESTRA` com 32 bytes aleatórios codificados em Base64. Em desenvolvimento, **Run Configurations → Environment** no Eclipse aceita essa variável. Gere o valor em um terminal privado com `openssl rand -base64 32` e mantenha uma cópia segura fora do repositório e do banco. Use a mesma chave mestra entre reinicializações e réplicas do mesmo ambiente. A troca isolada da chave impede a leitura dos registros já protegidos.
2. Iniciar a versão atual com o Liquibase habilitado. A migration `3-configuracoes-servicos-externos` cria os metadados com valores vazios em `configuracao_sistema`. Ela preserva a seleção `SMS_PROVEDOR_ATIVO`. O rollback é bloqueado depois que houver valores cadastrados para os serviços.
3. No painel **Configurações → Sistema**, cadastrar a API Key e a origem HTTPS da conta Infobip, no formato `https://<conta>.api.infobip.com`. Informe a origem sem caminho, consulta ou fragmento. As antigas variáveis `INFOBIP_API_KEY` e `INFOBIP_BASE_URL` deixam de alimentar o envio. Cadastre ambas no painel ao implantar a versão atual.
4. Manter `INFOBIP_SMS_SENDER` no ambiente quando a conta exigir um remetente explícito. O perfil `local` preserva o padrão `InfoSMS`. A Stone é cadastrada no painel e fica disponível para configuração futura.

As API Keys usam AES-256-GCM com nonce aleatório a cada gravação. O serviço e a chave de configuração fazem parte dos dados autenticados. O banco guarda só o valor cifrado para campos sensíveis. A URL é armazenada como texto. Cada envio resolve o provedor ativo e lê as configurações atuais. Campo secreto vazio preserva o valor anterior e salvar o formulário não chama provedores externos. A auditoria armazena apenas serviço, identificador da configuração, operador e aplicação.

Para confirmar envio real, solicite um código com um destinatário autorizado e confirme o recebimento no aparelho. O `messageId` referencia a aceitação da solicitação pela Infobip. A entrega pode ser verificada no aparelho ou pelo relatório da conta. [Guia oficial da Infobip](https://www.infobip.com/docs/developer-resources/quickstart).

### Administração

A tela **Configurações → Sistema** usa as rotas abaixo. A autorização exige `PLATAFORMA_ADMINISTRAR` na aplicação reservada.

| Método e rota | Resultado |
| --- | --- |
| `GET /api/v1/admin/configuracoes` | Lista a configuração da seleção de SMS. |
| `GET /api/v1/admin/configuracoes/sms/provedores` | Lista os provedores de SMS registrados. |
| `GET /api/v1/admin/configuracoes/sms/provedor-ativo` | Lê a configuração de seleção de SMS. |
| `PUT /api/v1/admin/configuracoes/sms/provedor-ativo` | Persiste a seleção de SMS. |
| `GET /api/v1/admin/configuracoes/servicos` | Lista serviços e metadados de configuração. |
| `GET /api/v1/admin/configuracoes/servicos/{servico}` | Lê os valores do serviço solicitado, incluindo a API Key descriptografada quando cadastrada. A resposta usa `Cache-Control: no-store`. |
| `PUT /api/v1/admin/configuracoes/servicos/{servico}` | Atualiza as configurações submetidas no objeto `valores`. A resposta indica credenciais cadastradas, sem expor seus valores. |

O painel carrega o detalhe de cada serviço e exibe as API Keys em campos selecionáveis. A visualização integral está disponível aos administradores autorizados durante a sessão.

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
| GET `/` | — | `id`, `email`, `nome`, `telefone`, `situacaoTelefone`, `pendencias` |
| PUT `/` | `nome` e/ou `telefone` | Cadastro atualizado. Campo omitido ou nulo preserva o valor e texto vazio limpa o campo. |
| POST `/telefone/confirmacao` | `telefone` | `idDesafio`, `telefoneMascarado`, `expiraEm` e `cadastro` após aceitação pelo provedor |
| POST `/telefone/confirmacao/reenviar` | — | Novo desafio para o número atual |
| POST `/telefone/confirmacao/validar` | `idDesafio`, `codigo` | Cadastro com telefone verificado após a validação |

O telefone brasileiro é normalizado para `+55` seguido de DDD e número. A restrição `uk_usuario_telefone` também vale para números pendentes. Somente a confirmação de um desafio enviado para o número atual preenche `telefone_verificado_em`. Alterar ou remover o número invalida os desafios e limpa a data. O cadastro progressivo indica as pendências de nome, telefone e confirmação de telefone, sem condicionar o login.

O código de seis dígitos expira em cinco minutos e tem cinco tentativas por desafio. O intervalo de envio é de 60 segundos por usuário e por número. Cada um tem cota de cinco solicitações por janela de 24 horas, inclusive quando o provedor falha. O banco guarda o hash BCrypt. A chamada ao gateway usa o `SmsService`; erros do provedor retornam mensagem genérica. O código não faz parte da resposta.

Os endpoints administrativos de criação e edição aceitam `telefone` opcional e retornam `situacaoTelefone`. Enviar texto vazio na edição remove o telefone. O painel só lê a situação de verificação. Os códigos `PLATAFORMA_EMPRESA` e `PLATAFORMA_TRABALHADOR` são concessões independentes no catálogo existente e não equivalem à aprovação documental.

## Testes

`mvn clean verify` compila, executa os testes que independem de PostgreSQL e gera o JAR executável em `target/`. Para executar as quatro suítes de integração, use uma instância de teste com o banco `hub_de_servicos` já migrado e exporte `DATABASE_USERNAME`, `DATABASE_PASSWORD` e `TESTE_DATABASE_URL` com a conexão JDBC da instância de teste:

```sh
TESTE_PERSISTENCIA_POSTGRES=true TESTE_AUTENTICACAO_POSTGRES=true \
  TESTE_ADMINISTRACAO_POSTGRES=true TESTE_APP_POSTGRES=true mvn verify
```

`TESTE_POSTGRES_SCHEMA` permite indicar um schema de teste já migrado. O padrão é `public`. As suítes gravam registros temporários e a sequência de auditoria pode avançar. Elas verificam persistência, autenticação, renovação concorrente, logout, isolamento e operações administrativas.

## Preferências cadastrais do aplicativo

As rotas abaixo exigem sessão do aplicativo. O usuário é identificado pela sessão.

| Rota | Comportamento |
| --- | --- |
| `GET /api/v1/app/perfil` | Inclui papéis selecionados, remuneração pretendida e último município identificado. |
| `PUT /api/v1/app/perfil` | Aceita `remuneracao` com `valorHora` e `valorDiaria`, decimais em reais enviados como texto no formato `"25.00"`. A omissão do objeto preserva os valores e campos vazios no objeto removem os respectivos valores. A edição exige o papel Trabalhador selecionado. |
| `PUT /api/v1/app/perfil/papeis/{papel}` | `papel` aceita `EMPRESA` ou `TRABALHADOR`. Envie `{"selecionado":true}` ou `{"selecionado":false}`. Os papéis são independentes e correspondem às concessões diretas Empresa e Trabalhador da Área Administrativa. |
| `PUT /api/v1/app/perfil/localizacao` | Recebe `cidade` e `estado` (UF ou nome), identifica o município no catálogo e registra o código IBGE e o instante da observação. Retorna HTTP 422 se o município for desconhecido. Use `confirmada: true` somente após confirmação explícita para substituir uma escolha manual. |
| `GET /api/v1/app/perfil/municipios?nome=...` | Pesquisa por nome no catálogo do IBGE, sem distinguir acentos, com até 25 resultados. |
| `PUT /api/v1/app/perfil/localizacao/manual` | Recebe `codigoIbge` e persiste a escolha no mesmo campo de município, com a origem manual. |

O catálogo versionado `municipios-ibge.csv` foi extraído da [API de Localidades do IBGE](https://servicodados.ibge.gov.br/api/v1/localidades/municipios) em 14/11/2026. Use um novo changeset para futuras atualizações do catálogo. A API recebe os nomes já resolvidos no Android e não armazena coordenadas.

O changeset de unificação preserva as concessões administrativas e agrega as seleções positivas antigas do aplicativo. Depois da migration, reinicie o backend para que a execução passe a consultar apenas `usuario_permissao_plataforma`.

Consulte o [planejamento de notificações push](docs/planejamento-notificacoes-push.md).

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
