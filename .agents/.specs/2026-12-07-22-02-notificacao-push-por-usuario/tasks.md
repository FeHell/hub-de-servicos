# Tarefas: notificação push persistida por usuário

Estado: spec criada em 07/12/2026 e **aprovada como está** pelo usuário na
mesma data. Código implementado e changeset 8 aplicado localmente com
inicialização validada em 08/12/2026; suíte PostgreSQL e disparo real
pendentes (ver Resultado).

## Aprovação

- [x] Aprovar esta spec e o plano, incluindo: (a) criação pendente antes do
      FCM com visibilidade só após entrega aceita; (b) lotes multicast e
      payload atuais, sem `id` de notificação individual; (c) nenhuma tela
      nova no Android nesta etapa; (d) nenhum backfill de disparos anteriores.

## Persistência

- [x] Criar `NotificacaoPushEntity`, `EntregaPushEntity` e
      `StatusEntregaPush` em `entity/marketing`, com mapeamentos explícitos e
      transições de estado nas próprias entidades.
- [x] Criar a migration `8-notificacao-push-por-usuario` em
      `db/migration/marketing/`, incluí-la no changelog master e conferir
      que nenhum changeset aplicado foi alterado.
- [x] Criar `NotificacaoPushRepository` e `EntregaPushRepository` com as
      consultas da spec (caixa de entrada, visibilidade por entrega aceita,
      isolamento por usuário/aplicação).
- [x] Substituir o uso de `listarTokensElegiveis` no envio pela consulta de
      instalações elegíveis com id, usuário e token, mantendo os filtros
      atuais de elegibilidade por público.

## Preparação e envio

- [x] Refatorar `DisparosPushService.preparar()` para criar disparo,
      notificações por usuário e entregas `PENDENTE` por instalação na mesma
      transação, devolvendo os destinatários ao envio; manter o conflito 409
      para disparo `PROCESSANDO` da mesma mensagem.
- [x] Adaptar `EnvioPushFirebaseService` para correlacionar cada resposta do
      FCM à sua entrega (`ACEITO` com `provedor_mensagem_id`, `FALHOU` com
      `erro_codigo`), preservando lotes de 500, desativação de tokens
      `UNREGISTERED`, logs sem dados sensíveis e os contadores atuais.
- [x] Marcar como `FALHOU` as entregas pendentes nos caminhos de falha de
      configuração do Firebase e de erro interno, sem tornar notificações
      visíveis.

## Caixa de entrada do app

- [x] Criar `NotificacaoInfoBean` e o serviço de consulta do app (listar
      paginado somente notificações aceitas do usuário da sessão; marcar
      como lida de forma idempotente; 404 para outro usuário ou sem aceite).
- [x] Adicionar `GET /api/v1/app/notificacoes` e
      `PUT /api/v1/app/notificacoes/{id}/leitura` em
      `NotificacoesAppController`, manter `PUT`/`DELETE /fcm` atuais e
      proteger as rotas em `SegurancaWeb`.

## Testes e documentação

- [x] Adaptar `EnvioPushFirebaseServiceTest` e
      `AdministracaoMarketingServiceTest` ao novo fluxo e cobrir o serviço de
      caixa de entrada sem PostgreSQL (novos `DisparosPushServiceTest` e
      `ConsultaNotificacoesAppServiceTest`).
- [x] Executar `mvn clean verify` sem as suítes PostgreSQL e registrar o
      resultado (arquivo/quantidade de testes) nesta seção.
- [x] Atualizar o README do backend (tabelas, regra de visibilidade, novas
      rotas, sem backfill) e a nota no README do Android sobre a API de
      notificações sem tela nova nesta etapa.

## Gate de persistência e validação integrada

- [x] Confirmar o destino (`hub_de_servicos`/`public`) e o histórico
      Liquibase; executar `liquibase validate` e revisar `update-sql`
      (prévia mostrou também o changeset pré-existente
      `1-remover-fluxo-sms` pendente).
- [x] Aplicar somente o changeset `8-notificacao-push-por-usuario` no
      destino confirmado pelo usuário e reiniciar o backend com
      `ddl-auto: validate` (Liquibase desabilitado nessa execução, para não
      aplicar o `remover-sms`), registrando separadamente build, validação
      do changelog, migration aplicada e inicialização.
- [ ] Executar a suíte PostgreSQL da criação de notificações/entregas e da
      caixa de entrada em banco isolado e migrado (vários dispositivos por
      usuário, públicos por papel, sem destinatários, isolamento).
- [ ] Disparar push real de teste e confirmar no banco e em
      `GET /api/v1/app/notificacoes` as notificações criadas; entrega em
      aparelho fica pendente explícita se credenciais/instalação de teste
      estiverem indisponíveis.

## Resultado

Implementação realizada em 07/12/2026 a partir da aprovação registrada acima.
Nenhum código do frontend ou do Android foi alterado (apenas a nota no
README do Android).

- Testes focados sem PostgreSQL: **12 executados, 0 falhas** —
  `EnvioPushFirebaseServiceTest` (3, incluindo correlação aceite/falha com
  `UNREGISTERED` e falha de configuração marcando a entrega),
  `DisparosPushServiceTest` (2: 1 notificação por usuário com 2 dispositivos
  e 1 por instalação; sem elegíveis não cria linhas),
  `ConsultaNotificacoesAppServiceTest` (3: listagem do retrato, leitura
  idempotente, 404 de outro usuário) e
  `AdministracaoMarketingServiceTest` (4 casos parametrizados).
- `mvn -o clean verify` sem PostgreSQL: **110 testes, 42 skipped, 1 falha** —
  `ContratosCompatibilidadeTest.preservaValidacaoDosElementosDeListasEMapasSemExporValoresWriteOnly`
  (configurações, sem relação com esta mudança). A mesma falha ocorre num
  worktree limpo do HEAD anterior, assim como a divergência então existente
  em `MapeamentoPersistenciaTest` (esperava 19 entidades, já havia 23 no
  HEAD); o contador foi atualizado para 25 (23 + as 2 novas) e esse teste
  voltou a passar. `mvn -o -DskipTests package` concluiu com
  `BUILD SUCCESS` e gerou
  `target/hub-de-servicos-backend-1.0.0-SNAPSHOT.jar`.
- Gate de schema executado em 08/12/2026 no PostgreSQL local (autenticação
  local do usuário `fernandoluciooliveira`, sem as variáveis `DATABASE_*`):
  destino confirmado em somente leitura como `hub_de_servicos`/`public`,
  sem as tabelas novas e com o último changeset aplicado
  `8-firebase-conta-servico`. `liquibase validate` passou (“No validation
  errors found”) e a prévia `update-sql` mostrou dois pendentes: o
  pré-existente `1-remover-fluxo-sms` e o desta entrega. Por decisão do
  usuário, foi aplicada **somente a seção SQL do changeset 8** extraída da
  própria prévia, em transação única (DDL + registro em
  `public.databasechangelog`); o `remover-sms` **não** foi aplicado e
  continuou sendo o único pendente na nova prévia, com `validate` OK.
- Inicialização validada em 08/12/2026: backend iniciado no perfil `local`
  com `spring.liquibase.enabled=false` apenas nessa execução e
  `ddl-auto: validate` (EntityManagerFactory inicializado, “Started
  HubDeServicosApplication”, 26 repositórios JPA), encerrado em seguida.
  `GET /api/v1/app/notificacoes` sem token retornou 401 e as três rotas de
  notificações constam no OpenAPI (`/v3/api-docs`).
- Não executados: a suíte PostgreSQL da entrega (nenhum
  `TESTE_DATABASE_URL`/banco isolado configurado nesta sessão; gravar
  registros de teste no banco de desenvolvimento ficou fora da autorização
  dada) e o disparo push real de teste (exige as credenciais de admin e de
  app do usuário). No banco havia 1 instalação ativa, 1 mensagem e o
  Firebase DEV habilitado com credencial cadastrada, portanto o disparo
  pode ser feito pelo Swagger/painel com essas credenciais, conferindo em
  seguida `notificacao_push`/`entrega_push` e
  `GET /api/v1/app/notificacoes` com o token do app.
