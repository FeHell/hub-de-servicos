# Plano: caixa de entrada de notificações no app Android

## 1. Cliente HTTP das notificações (pacote `auth`)

1. Criar `NotificacoesApi.kt` em `auth/` com o modelo `NotificacaoPush`
   (`id`, `idDisparo`, `titulo`, `conteudo`, `criadaEm`, `lidaEm`, com
   `de(JSONObject)` no padrão de `Municipio.de`/`CadastroUsuario.de`, usando
   `optString`/`isNull` para `lidaEm`), o resultado paginado
   (`itens` + `total`) e a interface `NotificacoesApi`
   (`listarNotificacoes(acesso, pagina, tamanho)`,
   `marcarNotificacaoLida(acesso, idNotificacao)`).
2. Implementar os métodos em `ApiAutenticacao` (que passa a implementar
   também `NotificacoesApi`): GET em `/notificacoes?pagina=…&tamanho=…` e
   PUT em `/notificacoes/{id}/leitura`, ambos com `perfil = true`; validar
   o id como UUID antes da requisição, como o id do cartão. Nenhum log com
   título, conteúdo ou token.

## 2. Operação no modelo (`AutenticacaoModel`)

3. Receber `apiNotificacoes: NotificacoesApi` no construtor (atualizar
   `HubApplication` para passar a mesma instância de `ApiAutenticacao`).
4. Adicionar a operação de abertura da caixa de entrada seguindo
   `operarMunicipio`: na fila única, confirmar
   `sessao.restaurar()?.id == idUsuario`, buscar
   `listarNotificacoes(pagina = 0, tamanho = 20)` via
   `sessao.autenticado`, marcar em sequência cada item com `lidaEm` nulo
   via `marcarNotificacaoLida` (falha individual não interrompe as demais
   nem a exibição; registra-se apenas no resultado) e entregar na thread
   principal o resultado com os itens atualizados e a indicação de falha
   de marcação. Resultado nulo quando a sessão não confere ou a busca
   falha.

## 3. Gaveta e botão de sino (pacote `ui`)

5. Criar `GavetaNotificacoesView.kt`: `FrameLayout` de sobreposição com
   fundo `gastro_oliva_escuro` translúcido clicável e painel lateral
   (`min(360dp, 85% da largura)`, fundo `gastro_papel`, cantos esquerdos
   arredondados em 18dp via `GradientDrawable.cornerRadii`, elevação),
   cabeçalho com título serif bold `gastro_oliva` e botão fechar, área de
   lista rolável e estados (carregando, vazia, erro com “Tentar
   novamente”, aviso de falha de leitura). Itens em cartões
   `superficie(gastro_papel, 14, gastro_linha)` com título, conteúdo e
   data (`java.time`, `dd/MM/yyyy HH:mm`, pt-BR); não lidas com ponto
   `gastro_terracota` e título em negrito. Usar apenas helpers de
   `EstiloGastro.kt` e recursos `gastro_*`.
6. Animar abertura/fechamento com `translationX` do painel + alpha do
   fundo, `DecelerateInterpolator`, ~260 ms, respeitando
   `ValueAnimator.areAnimatorsEnabled()` (sem deslocamento quando
   desativadas). Fechar por fundo, X e voltar; dispensar sem animação no
   `onStop`.
7. Criar o drawable vetorial `gastro_fechar.xml` (X, tintado no uso) e os
   textos em `strings.xml` (título da gaveta, carregando, vazia, erro de
   carregamento, aviso de leitura e descrições de acessibilidade do sino
   e do fechar), reusando `tentar_novamente` existente.

## 4. Integração na `MainActivity`

8. Elevar a raiz para um `FrameLayout` (scroll atual + gaveta como irmã,
   inicialmente sem visibilidade), mantendo os insets/padding atuais no
   scroll, para a gaveta sobreviver às redesenhas de `conteudo`.
9. Estender `marca()` com o botão de sino à direita do título (48×48 dp,
   `ic_notificacao` tintado `gastro_oliva`, fundo
   `acaoVisual(gastro_terracota_clara, 12)`, `contentDescription`),
   exibido somente quando houver usuário autenticado na tela
   (Home/Perfil/Credenciamento/Cartão). O clique abre a gaveta e chama a
   operação do item 4 com o `id` do usuário da sessão.
10. Interceptar o voltar com a gaveta aberta antes do tratamento atual de
    telas (`onBackPressed` e `OnBackInvokedCallback`): fecha a gaveta e
    consome o evento; dispensar a gaveta no `onStop` cancelando animações.

## 5. Testes e documentação

11. Estender `ApiAutenticacaoTest` (servidor falso local) com os casos de
    GET paginado (parse de itens, `total` e `lidaEm` nulo/texto) e de PUT
    de leitura (rota, Bearer, parse do retorno), mantendo os casos
    existentes de token FCM.
12. Atualizar o README do Android: sino no header, gaveta lateral com
    transição, marcação de leitura ao abrir, primeira página de 20 e
    limites da etapa.
13. Executar `./gradlew testDebugUnitTest assembleDebug` e registrar o
    resultado; sem emulador/aparelho disponível, a conferência visual
    (animação, cores, toque fora/X/voltar) fica pendente explícita nas
    tarefas.
