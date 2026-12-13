# Caixa de entrada de notificações no app Android

## Objetivo

Exibir no app Android, para o usuário logado, a sua caixa de entrada de
notificações push persistidas no backend, numa gaveta lateral direita
suave, aberta pelo botão de sino no topo da tela. Ao abrir a gaveta, as
notificações carregadas e ainda não lidas são marcadas como lidas
(`lida_em` preenchido no backend).

## Estado atual (diagnóstico)

- O backend já expõe `GET /api/v1/app/notificacoes` (paginado, somente
  notificações com entrega aceita do usuário da sessão) e
  `PUT /api/v1/app/notificacoes/{id}/leitura` (idempotente, grava
  `lida_em`), entregues na spec `2026-12-07-22-02-notificacao-push-por-usuario`.
  O app ainda não consome essas rotas: o push é exibido apenas na bandeja
  do sistema por `HubFirebaseMessagingService`.
- A UI é programática, numa única `Activity`, sem layouts XML nem Compose:
  `MainActivity` monta um `ScrollView` com o conteúdo da tela atual
  (`conteudo`) e o redesenha a cada mudança de `Estado`. Helpers de estilo
  compartilhados ficam em `EstiloGastro.kt` (`dp`, `texto`, `superficie`,
  `acaoVisual`, `adicionar`) e as cores são os recursos `gastro_*`
  (`gastro_fundo`, `gastro_papel`, `gastro_oliva`, `gastro_oliva_escuro`,
  `gastro_terracota`, `gastro_terracota_clara`, `gastro_linha`,
  `gastro_texto`, `gastro_texto_suave`, `gastro_erro`).
- O header de todas as telas é `marca()` em `MainActivity.kt`: símbolo
  (`R.drawable.gastro_simbolo`) + título (`R.string.app_name`,
  "Conecta Cheff") com peso 1. Ele aparece também em Login/Cadastro.
- Já existe o ícone de sino `R.drawable.ic_notificacao` (vetor branco, hoje
  usado como small icon do push do sistema).
- O acesso autenticado é feito por `SessaoApp.autenticado { }` (renova o
  token em caso de 401), serializado na fila do model; operações pontuais
  com retorno por callback seguem o padrão de `operarMunicipio` no
  `AutenticacaoModel` (verifica `sessao.restaurar()?.id == idUsuario` na
  fila e posta o resultado na thread principal), sem bloquear a tela com
  `estado.carregando`.
- A animação de entrada existente (`animarEntrada`) usa
  `ValueAnimator.areAnimatorsEnabled()`, `DecelerateInterpolator` e 160 ms.

## Regras propostas

### Acesso pela tela

- Um botão de sino (ícone `ic_notificacao` tintado com `gastro_oliva`,
  área de toque mínima de 48×48 dp, fundo `acaoVisual` em
  `gastro_terracota_clara`) fica no header `marca()`, à direita do título.
- O sino aparece somente nas telas autenticadas (Home, Perfil,
  Credenciamento e Cartão de crédito); não aparece em Login, Cadastro ou
  Restaurar sessão.
- O sino tem `contentDescription` de notificações e não exibe
  contador/badge nesta etapa (o backend não expõe a quantidade não lida).

### Gaveta lateral

- A gaveta é uma sobreposição à direita sobre o conteúdo atual, fora do
  `ScrollView`/`conteudo` (irmã do scroll na raiz), para não ser destruída
  pelas redesenhas de tela:
  - fundo translúcido sobre o conteúdo (escurecimento em
    `gastro_oliva_escuro`), clicável para fechar;
  - painel de largura `min(360dp, 85% da largura da tela)`, altura total,
    fundo `gastro_papel`, cantos esquerdos arredondados e sombra/elevacao
    sobre o fundo, reutilizando somente cores `gastro_*` existentes;
  - cabeçalho interno com o título “Notificações” em serif bold
    `gastro_oliva` e botão fechar (48×48 dp, ícone vetorial novo de “X”
    tintado de `gastro_oliva`, `contentDescription` de fechar).
- Abertura e fechamento são animados: o painel desliza da direita para a
  posição final (e retorna) acompanhando o fade do fundo, com
  `DecelerateInterpolator` em torno de 260 ms; se as animações do sistema
  estiverem desativadas (`ValueAnimator.areAnimatorsEnabled()` falso), a
  gaveta aparece/some sem deslocamento, como já ocorre na entrada de tela.
- Fecha por toque no fundo, pelo botão fechar ou pelo botão voltar do
  sistema — o voltar fecha a gaveta antes de trocar de tela ou sair.
  Não há gesto de arrastar (swipe) nesta etapa.
- Ao parar a Activity com a gaveta aberta, ela é dispensada sem animação.

### Carregamento e leitura

- Abrir a gaveta dispara uma busca nova das notificações do usuário da
  sessão: `GET /api/v1/app/notificacoes?pagina=0&tamanho=20`, com o token
  renovado pela sessão quando necessário (`SessaoApp.autenticado`).
- Enquanto carrega, a gaveta exibe indicador de progresso e o texto
  “Carregando notificações…”; não exibe a lista anterior da abertura
  anterior.
- Após a busca, para cada item com `lidaEm` nulo, o app chama
  `PUT /api/v1/app/notificacoes/{id}/leitura` em sequência, na mesma
  operação em fila, e usa o `lidaEm` devolvido para atualizar o item. A
  lista só é exibida ao final dessas tentativas; itens marcados perdem o
  destaque de não lida.
- Se alguma marcação de leitura falhar, a lista ainda é exibida; os itens
  cuja leitura falhou mantêm o indicador de não lida e um aviso discreto
  informa que algumas notificações não puderam ser marcadas como lidas.
  Falha de marcação não bloqueia nem desfaz a exibição.
- Se a busca falhar (rede, resposta inválida ou sessão inválida), a
  gaveta exibe um estado de erro com texto de erro do padrão do app e um
  botão “Tentar novamente”, que repete a busca.
- Lista vazia exibe o estado vazio (“Nenhuma notificação por aqui…”),
  sem erro.
- Cada item exibe título (bold), conteúdo e a data/hora de criação
  formatadas no padrão pt-BR (`dd/MM/yyyy HH:mm`) a partir de `criadaEm`.
  Itens ainda não lidos (somente quando a marcação falhou) exibem um
  indicador circular `gastro_terracota` e o título em negrito.

### Serviço de rede no app

- Nova interface `NotificacoesApi` (pacote `auth`, no mesmo padrão de
  `PerfilApi`/`CredenciamentoApi`) com:
  - `listarNotificacoes(acesso, pagina, tamanho)` retornando os itens e o
    `total` da página (`PaginaNotificacoes`-equivalente no app);
  - `marcarNotificacaoLida(acesso, idNotificacao)` retornando a
    notificação atualizada.
- `ApiAutenticacao` implementa a interface com as rotas
  `/api/v1/app/notificacoes` (GET com `pagina`/`tamanho`) e
  `/api/v1/app/notificacoes/{id}/leitura` (PUT sem corpo), ambas com
  Bearer e `perfil = true` no helper existente. O id é validado como UUID
  antes da requisição, como já ocorre com o id do cartão.
- O modelo expõe a operação com guarda de identidade no padrão de
  `operarMunicipio`: só executa e entrega o resultado se a sessão
  restaurada continuar sendo o mesmo `idUsuario`; o resultado volta para
  a thread principal. Nenhum texto de notificação é registrado em log.

## Persistência

Nenhuma alteração de schema ou de backend: `lida_em` continua sendo um
instante (`timestamptz` nulo enquanto não lida); “marcar como lida” é a
chamada a `PUT …/{id}/leitura`, idempotente no servidor. O app não grava
as notificações localmente.

## Critérios de aceitação

- Nas telas autenticadas, o sino no header (logo + “Conecta Cheff” à
  esquerda) abre a gaveta deslizando da direita com fade do fundo, nas
  cores e raios do tema `gastro_*`, sem nova cor no app.
- Abrir a gaveta busca as notificações do usuário logado e marca como
  lidas (no backend, `lida_em` preenchido) todas as não lidas entre as 20
  carregadas; reabrir não gera novas chamadas de leitura para essas.
- Um usuário nunca vê nem marca a notificação de outro (guarda de sessão
  no app e isolamento já existente no backend, com 404).
- Lista vazia, carregamento e erro têm estados próprios legíveis, com
  “Tentar novamente” funcional no erro.
- Fechar por fundo, X ou voltar retorna ao conteúdo anterior sem trocar de
  tela; com animações do sistema desativadas, não há deslocamento.
- Os testes JVM existentes continuam passando, acrescidos dos casos de
  parse/rotas do novo cliente; `assembleDebug` gera o APK.

## Limites desta etapa

- Somente a primeira página (20 itens) é carregada e marcada; não há
  “carregar mais”, contador/badge de não lidas, gesto de swipe nem
  endpoint de “marcar todas” nesta etapa.
- Sem alteração no backend, no banco, no push do sistema
  (`HubFirebaseMessagingService` continua exibindo na bandeja) nem no
  painel administrativo.
- A validação visual em emulador/aparelho fica pendente explícita se nenhum
  dispositivo estiver disponível nesta sessão; testes JVM cobrem o cliente
  HTTP com servidor falso local, como já ocorre em `ApiAutenticacaoTest`.
