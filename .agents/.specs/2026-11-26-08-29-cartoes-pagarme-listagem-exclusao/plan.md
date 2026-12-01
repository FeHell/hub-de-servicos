# Plano — carteira Pagar.me: disponibilidade, listagem e exclusão

## Estratégia técnica

1. Diagnóstico seguro: rastrear os status e caminhos de erro de `GET /cartoes/configuracao` e `GET /cartoes`; distinguir ausência de public key, Stone credentials incompletas, secret key incompatível com ambiente, autorização e erro do provedor sem imprimir segredos.
2. Android: renderizar `erroPerfil`/mensagem segura na tela Cartão de Crédito e manter o texto genérico para erros sem detalhe seguro.
3. Serviço Pagar.me: consolidar chamadas HTTP autenticadas em cliente testável por mock. Manter `POST` de token existente; adicionar `GET` da wallet e `DELETE` do cartão pelo customer/card resolvidos no backend.
4. Listagem: parsear `data` e iterar por `paging.forward_cursor`, mapear apenas ID, bandeira e últimos quatro dígitos, sincronizar cache local e retornar cartões seguros. O provedor é fonte de verdade da wallet.
5. Exclusão: API Hub usa identificador do cartão; backend valida membership na carteira do usuário/aplicação/ambiente autenticados, chama DELETE do Pagar.me, remove cache apenas após confirmação e retorna lista atualizada.
6. Android: adicionar ação de exclusão com diálogo de confirmação, estado de carregamento/erro, chamar a API e renderizar a lista atualizada.
7. Segurança Web: declarar explicitamente `GET /api/v1/app/cartoes`, `GET /api/v1/app/cartoes/configuracao`, `POST /api/v1/app/cartoes` e `DELETE /api/v1/app/cartoes/{idCartao}` como rotas autenticadas; manter validação Empresa no serviço.
8. Android: preservar a instância do `CartaoCreditoView` nas atualizações transitórias da mesma tela; exibir erro sem perder o formulário e limpar campos apenas após sucesso.
9. Testes isolados com RestClient HTTP mockado, WebMvcTest da segurança e teste instrumentado Android. Não usar banco/conta real. Build backend e Android; testes que não gravam PostgreSQL. Revisar schema existente sem executar migração.
10. Android: usar entrada numérica visível para CVV e controlar o estado de carregamento da lista para recolher o formulário quando já houver cartão; oferecer ação explícita para adicionar outro.

## Componentes afetados

- Android: `CartaoCreditoView`, `MainActivity`, `AutenticacaoModel`, `ApiAutenticacao`, `CartoesApi`, recursos de texto e testes instrumentados.
- Backend: `CartoesAppController`, `CartoesAppService`, `SegurancaWeb` e teste HTTP sem banco.
- Não renomear entidades ou modificar contratos externos fora dos endpoints Hub necessários.

## Riscos e decisões

- O formato exato do envelope de listagem deve ser confirmado com o endpoint e o exemplo usado pelo cliente do usuário; prever resposta paginada sem ignorar cartões adicionais.
- A exclusão no provedor é uma operação destrutiva e irreversível para o cartão salvo. A UI exigirá confirmação.
- A resposta 503 não basta para identificar a configuração ausente; a UI/log seguro deve ajudar a distinguir hipóteses sem revelar credenciais.
- Não chamar Stone/Pagar.me real durante testes.
- A migration existente foi aplicada localmente segundo o usuário; não alterar nem executar operações no PostgreSQL sem confirmação explícita do destino.

## Validação

- Testes backend mockados: métodos/URLs, Basic Auth sem exposição, parsing da listagem, ownership/autorização, exclusão somente após resposta positiva, erros 401/403/404/5xx, reconciliação/cache.
- Testes Android: exibição de mensagem detalhada segura, confirmação/exclusão, loading, erro e atualização da lista.
- Executar `mvn ...` sem testes PostgreSQL e `./gradlew assembleDebug testDebugUnitTest`.
- Não executar Liquibase update, teste PostgreSQL de escrita ou API externa real sem autorização e destino confirmados.


## Resultado da validação

- Backend: `mvn -DskipTests package` e `mvn -Dtest=ClienteCartoesPagarmeTest test` passaram; os 4 testes mockam respostas do provedor.
- Android: `./gradlew assembleDebug testDebugUnitTest` passou, incluindo teste JVM de DELETE.
- Sem acesso PostgreSQL, alteração de schema ou chamada real Pagar.me. Portanto, a inicialização da aplicação com o banco local não foi validada.

## Resultado da correção de acesso e retenção

- `mvn -Dtest=AutenticacaoHttpTest test`: 7 testes passaram. O slice HTTP confirmou 401 para requisição sem sessão e POST autenticado encaminhado ao controller e serviço mockado.
- `./gradlew :app:compileDebugKotlin :app:assembleDebug :app:assembleDebugAndroidTest`: build passou.
- `./gradlew :app:connectedDebugAndroidTest`: 2 testes passaram no Pixel 8 Pro API 35, incluindo retenção dos valores em loading/erro e limpeza somente após sucesso.
- Nenhum teste acessou PostgreSQL ou Pagar.me real.
