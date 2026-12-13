# Tarefas: caixa de entrada de notificações no app Android

Estado: spec criada em 08/12/2026 e **aprovada pelo usuário na mesma data
(“Aprovar e implementar”)**; implementação concluída e conferida em
emulador em 08/12/2026.

## Aprovação

- [x] Aprovar esta spec e o plano, incluindo: (a) marcar como lidas, ao
      abrir, todas as não lidas da primeira página de 20; (b) sino somente
      nas telas autenticadas e sem badge/contador; (c) fechar por fundo,
      X ou voltar, sem gesto de swipe; (d) nenhuma alteração de backend
      ou de banco nesta etapa.

## Cliente HTTP

- [x] Criar o modelo `NotificacaoPush` e a interface `NotificacoesApi` em
      `auth/`, com parse no padrão de `Municipio.de`/`CadastroUsuario.de`.
- [x] Implementar `listarNotificacoes` e `marcarNotificacaoLida` em
      `ApiAutenticacao` (Bearer, rotas `/notificacoes` e
      `/notificacoes/{id}/leitura`, validação do id como UUID).

## Modelo

- [x] Receber `NotificacoesApi` em `AutenticacaoModel` e em
      `HubApplication`.
- [x] Implementar a abertura da caixa de entrada no padrão de
      `operarMunicipio`: guarda de identidade, busca da primeira página,
      marcação sequencial das não lidas com tolerância a falha individual
      e entrega do resultado na thread principal.

## Interface

- [x] Criar `GavetaNotificacoesView` (fundo, painel lateral direito,
      cabeçalho com fechar, estados carregando/vazia/erro e itens com
      título, conteúdo, data formatada e indicador de não lida), somente
      com cores/raios `gastro_*` e helpers de `EstiloGastro.kt`.
- [x] Animar abertura/fechamento (deslize da direita + fade, ~260 ms,
      `DecelerateInterpolator`, sem deslocamento com animações
      desativadas) e dispensar no `onStop`.
- [x] Adicionar o botão de sino ao header `marca()` (somente telas
      autenticadas), a raiz em `FrameLayout` com a gaveta sobre o scroll,
      o drawable `gastro_fechar.xml`, as strings novas e o voltar com
      precedência para fechar a gaveta.

## Testes e documentação

- [x] Estender `ApiAutenticacaoTest` com GET paginado e PUT de leitura
      (rota, Bearer e parse), mantendo os casos existentes.
- [x] Atualizar o README do Android com a caixa de entrada e os limites
      da etapa.
- [x] Executar `./gradlew testDebugUnitTest assembleDebug` e registrar o
      resultado nesta seção.
- [x] Conferir visualmente em emulador/aparelho (animação, cores, fundo,
      X e voltar); se nenhum dispositivo estiver disponível, manter este
      item desmarcado com a justificativa.

## Resultado

Implementação realizada em 08/12/2026 a partir da aprovação registrada
acima. Nenhum arquivo do backend, do painel ou de migration foi alterado
nesta etapa.

- `./gradlew --offline :app:testDebugUnitTest assembleDebug` concluiu com
  `BUILD SUCCESS`: 40 testes JVM, 1 skipped (integração com backend via
  `HUB_ANDROID_API_TESTE`), 0 falhas — incluindo os novos casos de cliente
  em `ApiAutenticacaoTest` (GET paginado com parse de `lidaEm` nulo/texto e
  PUT de leitura, com rota e Bearer conferidos no servidor falso). APK em
  `app/build/outputs/apk/debug/app-debug.apk`.
- Conferência visual no emulador `emulator-5554` (APK debug instalado,
  backend do Eclipse já em execução na porta 8080): o sino aparece no topo
  da Home à direita de “Conecta Cheff”; ao tocá-lo, a gaveta desliza da
  direita sobre o conteúdo escurecido, com cabeçalho “Notificações”, botão
  X, cartões no tema `gastro_*` e data formatada pt-BR. Para exercitar a
  lista, foi semeada no banco local uma notificação aceita para a conta de
  teste do emulador — além de uma notificação real anterior — e ambas
  apareceram na gaveta; ao abrir, as duas tiveram `lida_em` gravado no
  backend (`notificacao_push`), e o botão voltar fechou a gaveta sem sair
  da Home. As linhas sintéticas semeadas foram removidas em seguida,
  restando somente a notificação real anterior, já marcada como lida.
