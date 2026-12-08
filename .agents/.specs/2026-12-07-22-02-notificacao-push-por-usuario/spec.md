# Notificação push persistida por usuário

## Objetivo

Fazer com que cada push de Marketing efetivamente enviado crie, no backend,
uma notificação persistida para cada usuário destinatário, com o registro da
entrega por dispositivo. A notificação passa a ser consultável pelo app
autenticado como caixa de entrada, sem alterar o conteúdo exibido pela
bandeja do sistema Android nem os contratos atuais do painel administrativo.

## Estado atual (diagnóstico)

- `mensagem_marketing` guarda o modelo editável (título, conteúdo, público).
- `disparo_push` guarda **um** retrato por envio: título, conteúdo, público,
  `id_solicitante` (o admin), status e contadores agregados
  (`total_destinatarios`, `total_aceitos`, `total_falhas`).
- `instalacao_push` guarda 1 linha por token/dispositivo (`id_usuario`,
  `id_aplicacao`, `token_fcm` único, `ativo`).
- `EnvioPushFirebaseService` seleciona apenas tokens (`List<String>`), envia
  em lotes de até 500 e descarta a identidade dos destinatários: não há
  linha por usuário, endpoint de caixa de entrada nem confirmação de
  leitura/entrega/abertura. "Aceito" significa apenas a resposta do FCM.

## Regras propostas

- Para cada disparo, a seleção de destinatários usa exatamente os mesmos
  critérios atuais de `listarTokensElegiveis`: instalação ativa, usuário
  ativo, vínculo ativo à aplicação do app (`hub-de-servicos-app`), aplicação
  ativa e, conforme o público, `PLATAFORMA_EMPRESA`/`PLATAFORMA_TRABALHADOR`
  ativa. O filtro por papel continua sendo o único critério desta etapa.
- Para cada **usuário** elegível é criada exatamente 1 notificação por
  disparo, mesmo que ele tenha vários dispositivos instalados.
- Para cada **instalação** elegível do usuário é criada exatamente 1 entrega
  vinculada à sua notificação.
- Notificação e entregas são persistidas com a entrega em estado
  `PENDENTE`, em transação concluída **antes** da chamada externa ao FCM.
- Após a resposta do FCM, cada entrega passa a `ACEITO` (com o identificador
  da mensagem do provedor) ou `FALHOU` (com o código do erro do provedor).
  Tokens `UNREGISTERED` continuam sendo desativados em `instalacao_push`.
- Uma notificação é visível na caixa de entrada do app somente quando pelo
  menos uma de suas entregas estiver `ACEITO`. Divergência entre envio e
  gravação (queda do processo) pode deixar entregas `PENDENTE` para
  reconciliação operacional; não haverá nova tentativa automática nesta etapa.
- A leitura é por usuário: `lida_em` é único mesmo com vários dispositivos,
  e marcar como lida é idempotente.
- Repetir o disparo da mesma mensagem é um novo envio: gera novo
  `disparo_push` e novas notificações/entregas. As restrições de unicidade
  valem dentro de um único disparo.
- O título e o conteúdo lidos na caixa de entrada vêm do retrato imutável em
  `disparo_push`; nenhuma cópia adicional do texto é criada.
- Se a configuração do Firebase estiver indisponível ou o envio lançar erro
  interno, as entregas ainda `PENDENTE` são marcadas `FALHOU` e nenhuma
  notificação se torna visível, preservando o comportamento atual de status
  e contadores do disparo.
- O token FCM nunca é copiado para a notificação/entrega nem exposto ao
  painel ou ao app de outro usuário. Logs continuam sem token, título ou
  conteúdo.

## Modelo de persistência

### `notificacao_push` (1 por disparo × usuário)

| Coluna | Tipo | Regra |
| --- | --- | --- |
| `id` | uuid | PK gerada |
| `id_disparo` | uuid | FK → `disparo_push`, não nula |
| `id_usuario` | uuid | FK → `usuario`, não nula; retrato do destinatário no envio |
| `id_aplicacao` | uuid | FK → `aplicacao` do app, não nula |
| `criada_em` | timestamptz | instante da criação (preparação do disparo) |
| `lida_em` | timestamptz | nulo até a primeira leitura |

- Unicidade: `(id_disparo, id_usuario, id_aplicacao)`.
- Índice de leitura: `(id_usuario, id_aplicacao, criada_em)` para a caixa de
  entrada ordenada da mais recente para a mais antiga.

### `entrega_push` (1 por disparo × instalação)

| Coluna | Tipo | Regra |
| --- | --- | --- |
| `id` | uuid | PK gerada |
| `id_notificacao` | uuid | FK → `notificacao_push`, não nula |
| `id_instalacao` | uuid | FK → `instalacao_push`, não nula |
| `status` | varchar | `PENDENTE`, `ACEITO` ou `FALHOU` |
| `provedor_mensagem_id` | varchar | id retornado pelo FCM quando aceito; nulo nos demais estados |
| `erro_codigo` | varchar | código de erro (`UNREGISTERED`, demais `MessagingErrorCode` ou código interno de configuração); nulo quando aceito |
| `criado_em` / `atualizado_em` | timestamptz | criação e última mudança de estado |

- Unicidade: `(id_notificacao, id_instalacao)`.
- Índice: `(id_notificacao, status)` para a regra de visibilidade da caixa de
  entrada e para a conferência dos contadores.

A migration Liquibase entra como changeset novo em
`db/migration/marketing/` (arquivo e id `8-notificacao-push-por-usuario`),
incluído no fim do changelog master após
`configuracao/firebase-conta-servico.xml`. Rollback remove `entrega_push` e
depois `notificacao_push`, sem preservar as linhas criadas.

## Contrato funcional

O disparo administrativo não muda: continua
`POST /api/v1/admin/marketing/mensagens/{id}/disparos`, com os mesmos status
do disparo (`PROCESSANDO`, `ENVIADO`, `PARCIAL`, `FALHOU`,
`SEM_DESTINATARIOS`) e os mesmos contadores por instalação/token que o
painel já exibe hoje. A consulta ao histórico de disparos também não muda.

Novas rotas do app, sempre sobre a conta da sessão (usuário e aplicação
resolvidos do JWT, como já ocorre em `NotificacoesAppController`):

| Rota | Comportamento |
| --- | --- |
| `GET /api/v1/app/notificacoes?pagina=&tamanho=` | Caixa de entrada paginada (página desde 0, tamanho 1–100) do usuário da sessão, só com notificações que tenham ao menos uma entrega `ACEITO`, da mais recente para a mais antiga. Cada item traz `id`, `idDisparo`, `titulo`, `conteudo`, `criadaEm` e `lidaEm`. |
| `PUT /api/v1/app/notificacoes/{id}/leitura` | Marca `lida_em` com o instante atual e retorna a notificação; chamada repetida preserva o primeiro instante. Notificação inexistente, de outro usuário ou ainda sem entrega aceita retorna 404. |

As rotas de token atuais continuam: `PUT`/`DELETE /api/v1/app/notificacoes/fcm`.

## Critérios de aceitação

- Um disparo para N instalações de M usuários (M ≤ N) cria exatamente M
  notificações e N entregas, sem duplicar usuário com vários dispositivos.
- Nenhuma entrega é enviada ao FCM antes de a transação de preparação ser
  confirmada; se o FCM recusar uma instalação, apenas a entrega dela é
  `FALHOU` e, se `UNREGISTERED`, a instalação é desativada como hoje.
- Com uma entrega `ACEITO`, a notificação aparece na caixa de entrada do
  dono; sem nenhuma entrega aceita, ela não aparece para ninguém.
- Um usuário não lista nem marca como lida a notificação de outro usuário
  (404 sem revelar existência).
- Disparo sem destinatários elegíveis não cria notificação nem entrega e
  mantém o status `SEM_DESTINATARIOS`.
- Falha de configuração do Firebase ou erro interno marca as entregas
  pendentes como `FALHOU`, mantém o resumo de erro atual e não torna
  notificações visíveis.
- Os Beans de transporte novos seguem a convenção Java do projeto (sufixo
  `Bean`, montagem em etapas, sem objeto novo em retorno ou em argumentos de
  outro construtor) e nenhum contrato JSON existente é alterado.
- Build e testes sem PostgreSQL passam; migration, aplicação no banco e
  inicialização validada seguem a barreira do `AGENTS.md`, com cada etapa
  registrada separadamente no retorno.

## Limites desta etapa

- Sem backfill: disparos já concluídos não têm destinatários preservados e
  não gerarão notificações retroativas.
- Sem tela de caixa de entrada no Android nesta etapa; o push continua na
  bandeja do sistema e o payload permanece o atual (`idMensagem`,
  `idDisparo`, título e conteúdo). Deep link por notificação e envio
  individual por token ficam para etapa futura, se necessários.
- Sem alteração no painel administrativo: nenhum destinatário individual é
  exposto na área de Marketing.
- Sem fila/outbox nem reagendamento: o disparo continua síncrono, como hoje.
  Persistir pendente antes da chamada externa apenas torna o resultado
  reconciliável depois, sem nova tentativa automática.
- Não migrar nem alterar o PostgreSQL sem confirmar o destino
  (`hub_de_servicos`, schema `public`) e obter autorização explícita.
