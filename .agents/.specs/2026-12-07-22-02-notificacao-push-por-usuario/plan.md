# Plano: notificação push persistida por usuário

## 1. Persistência (backend)

1. Criar as entidades `NotificacaoPushEntity` e `EntregaPushEntity` e o enum
   `StatusEntregaPush` (`PENDENTE`, `ACEITO`, `FALHOU`) em
   `entity/marketing`, com mapeamentos explícitos de tabela/coluna e os
   métodos de transição de estado das próprias entidades
   (`registrarAceite`, `registrarFalha`, `marcarLida`), sem setters genéricos
   de campos imutáveis.
2. Criar a migration Liquibase `8-notificacao-push-por-usuario` em
   `db/migration/marketing/notificacao-push-por-usuario.xml` (tabelas,
   FKs, unicidades, índices e rollback conforme a spec) e incluí-la no
   `db.changelog-master.xml`, ao final, após
   `configuracao/firebase-conta-servico.xml`. Nenhum changeset aplicado é
   alterado. Validar declaração com `ddl-auto: validate` antes de qualquer
   reinicialização (gate do `AGENTS.md`).
3. Adicionar `NotificacaoPushRepository` (busca paginada da caixa de entrada
   com `exists` de entrega `ACEITO`, busca visível por usuário/aplicação
   para leitura) e `EntregaPushRepository` (persistência das entregas da
   preparação e atualização em lote dos desfechos, sem expor token).
4. Estender `InstalacaoPushRepository` com a consulta das instalações
   elegíveis retornando `id`, `id_usuario` e `token_fcm` das instalações —
   os mesmos filtros da atual `listarTokensElegiveis`, que passa a ser
   substituída por essa consulta no envio. Nenhum outro consumidor depende
   dela além de `EnvioPushFirebaseService` e seu teste.

## 2. Preparação do disparo com destinatários persistidos

5. Refatorar `DisparosPushService.preparar()` para, na mesma transação:
   bloquear a mensagem (`buscarParaDisparo`), recusar disparo `PROCESSANDO`
   concorrente (409 atual), selecionar as instalações elegíveis pelo público,
   criar o `DisparoPushEntity` com o retrato atual, criar 1
   `NotificacaoPushEntity` por usuário distinto e 1 `EntregaPushEntity`
   `PENDENTE` por instalação, e devolver o disparo junto com a lista de
   destinatários da entrega (id da entrega, id da notificação, id da
   instalação e token) em tipo interno do serviço de marketing.
6. Se nenhuma instalação for elegível, persistir apenas o disparo (como
   hoje) para que a conclusão registre `SEM_DESTINATARIOS`, sem notificações.
7. Manter o disparo síncrono: a transação de preparação é confirmada antes
   de qualquer chamada ao FCM.

## 3. Correlação do envio com as entregas

8. Adaptar `EnvioPushFirebaseService.enviar()` para receber o disparo e seus
   destinatários preparados, agrupar os tokens nos lotes atuais de até 500
   mantendo o mapa token → entrega do lote, e montar o mesmo
   `MulticastMessage` (título/conteúdo do retrato + dados `idMensagem` e
   `idDisparo`).
9. Para cada lote respondido, registrar o desfecho por entrega em transação
   curta própria (serviço de entregas): sucesso → `ACEITO` com
   `provedor_mensagem_id` de `SendResponse.getMessageId()`; falha →
   `FALHOU` com `erro_codigo` do `MessagingErrorCode` (ou da exceção); lote
   inteiro recusado → todas as entregas do lote `FALHOU`. Tokens
   `UNREGISTERED` continuam sendo desativados em `instalacao_push`.
10. Nos caminhos de falha anterior ao FCM (configuração indisponível) e de
    erro interno capturado em `AdministracaoMarketingService.disparar()`,
    marcar todas as entregas ainda `PENDENTE` como `FALHOU` com o código
    interno correspondente, antes de concluir o disparo. Os contadores e
    status agregados devolvidos em `ResultadoPush` permanecem os atuais.
11. Preservar os logs atuais (início, lotes, resumo, causa/stack trace em
    falha) sem incluir token, título, conteúdo ou dados pessoais; nenhum
    log novo com destinatário individual.

## 4. Caixa de entrada do app

12. Criar os Beans de transporte no padrão do projeto, em
    `dto/marketing/ContratosMarketing.java`:
    `NotificacaoInfoBean` (`id`, `idDisparo`, `titulo`, `conteudo`,
    `criadaEm`, `lidaEm`) montado em etapas a partir da notificação e do
    retrato do disparo.
13. Criar o serviço de consulta do app (em `service/app`, seguindo o padrão
    de `PerfilAppService`) para listar a caixa de entrada paginada do
    usuário da sessão e marcar como lida de forma idempotente, retornando
    404 para notificação inexistente, de outro usuário ou sem entrega
    aceita. Usuário e aplicação vêm da sessão resolvida como em
    `NotificacoesAppController`; nada é aceito do corpo ou da rota além do
    `id` da notificação.
14. Estender `NotificacoesAppController` mantendo a rota base
    `/api/v1/app/notificacoes`: `PUT`/`DELETE /fcm` (atuais) e os novos
    `GET /` e `PUT /{id}/leitura`, com `Cache-Control: no-store` como nas
    demais respostas do app. Incluir os dois novos matcher `authenticated()`
    em `configuracao/autenticacao/SegurancaWeb.java`.
15. Sem alteração no Android e no painel nesta etapa: payload, exibição na
    bandeja, tela de Marketing e contratos administrativos permanecem como
    estão. A caixa de entrada é apenas consumível pela API.

## 5. Documentação

16. Atualizar o README do backend: novas tabelas, momento da criação
    (pendente antes do FCM), regra de visibilidade ("aceito" do FCM ≠
    exibido/lido), novas rotas do app, ausência de backfill e limite do
    disparo síncrono sem nova tentativa. Registrar também uma nota no
    README do Android informando que as notificações passam a existir na API
    do app, sem tela nova nesta etapa.

## 6. Validação e barreira de persistência

17. Testes sem PostgreSQL: adaptar `EnvioPushFirebaseServiceTest` e
    `AdministracaoMarketingServiceTest` ao novo fluxo (destinatários
    preparados, correlação por lote, falha de configuração marcando
    entregas) e cobrir o novo serviço de caixa de entrada (paginação,
    isolamento por usuário, leitura idempotente, 404 sem entrega aceita).
18. Executar `mvn clean verify` (sem as suítes PostgreSQL) e registrar o
    resultado; suítes existentes de Android/painel não são afetadas, pois
    nenhum contrato deles muda.
19. Gate de schema do `AGENTS.md`: confirmar banco `hub_de_servicos` e
    schema `public` e o histórico Liquibase do destino; rodar
    `liquibase validate` e revisar `liquibase update-sql`; aplicar a
    migration somente com autorização explícita do destino; reiniciar o
    backend com `ddl-auto: validate` e registrar separadamente build,
    changelog, migration aplicada e inicialização validada.
20. Com o banco isolado e migrado, executar suíte PostgreSQL nova para a
    criação de notificações/entregas e a caixa de entrada (vários
    dispositivos do mesmo usuário, público por papel, sem destinatários,
    isolamento entre usuários), apenas com autorização do destino.
21. Enviar um disparo real de teste e confirmar no banco e na API do app as
    notificações criadas; entrega em aparelho continua dependendo de
    credenciais Firebase e de instalação Android conectada, e permanece
    pendente explícita se não executada.
