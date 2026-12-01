# Tarefas — carteira Pagar.me: disponibilidade, listagem e exclusão

- [x] Confirmar contrato de listagem e envelope Pagar.me V5 a partir das rotas fornecidas e documentação disponível.
- [x] Corrigir a visibilidade de mensagens de erro seguras da configuração/API na tela de cartões.
- [x] Validar chave pública por ambiente e manter a validação existente da secret key/ambiente no backend.
- [x] Implementar cliente Pagar.me testável com listagem GET (incluindo cursor) e exclusão DELETE, mantendo POST.
- [x] Sincronizar listagem remota com cache local usando somente ID, bandeira e últimos quatro dígitos.
- [x] Implementar endpoint Hub de exclusão e conferir associação do cartão com a carteira da identidade autenticada.
- [x] Adicionar ação de exclusão com confirmação e atualização da lista no app.
- [x] Criar testes mockados backend para inclusão/listagem/paginação/exclusão e teste JVM Android da rota DELETE.
- [x] Executar builds e testes permitidos; não gravar no PostgreSQL nem chamar Pagar.me real.
- [x] Revisar diff e segurança; registrar os resultados abaixo.

## Validação executada

- `mvn -DskipTests package`: passou (compilação e pacote; sem conexão PostgreSQL).
- `mvn -Dtest=ClienteCartoesPagarmeTest test`: passou, 4 testes, sem banco e sem chamadas externas.
- `./gradlew assembleDebug testDebugUnitTest`: passou, incluindo teste JVM da rota DELETE.
- `git diff --check`: passou.
- Não foram executados migrations, testes PostgreSQL, nem chamadas reais Pagar.me. A inicialização do backend/schema permanece fora desta validação.

## Correção do acesso ao endpoint e retenção do formulário

- [x] Permitir somente usuários autenticados do app nas rotas `/api/v1/app/cartoes`; manter a autorização Empresa no serviço.
- [x] Testar com WebMvcTest que requisições anônimas recebem 401 e requisições autenticadas POST chegam ao controller.
- [x] Preservar a instância e os campos do formulário durante estado de carregamento e em erros; não descartar dados antes de resposta confirmada.
- [x] Limpar PAN, documento, validade e CVV apenas após resposta de sucesso do backend.
- [x] Testar retenção do formulário em carregamento/erro e limpeza após sucesso no teste instrumentado Android.
- [x] Executar testes backend sem PostgreSQL e testes instrumentados Android; registrar resultados.
- [x] Executar builds backend e Android e registrar os resultados.

### Resultado desta correção

- `mvn -Dtest=AutenticacaoHttpTest test`: passou, 7 testes; inclui POST anônimo (401) e POST autenticado chegando ao `CartoesAppController` (200 e verificação do serviço mockado). Nenhum acesso a PostgreSQL.
- `./gradlew :app:compileDebugKotlin :app:assembleDebug :app:assembleDebugAndroidTest`: passou.
- `./gradlew :app:connectedDebugAndroidTest`: passou, 2 testes no Pixel 8 Pro API 35; inclui retenção dos campos durante carregamento/erro e limpeza após sucesso.
- As verificações de runtime/banco e chamadas reais à Pagar.me não foram executadas.

## Ajustes de exibição do formulário e CVV

- [x] Exibir os dígitos do Código de segurança no campo enquanto são digitados.
- [x] Colapsar o formulário quando a carteira carregada tem cartões e mostrar a ação “Adicionar outro cartão”.
- [x] Abrir o formulário automaticamente quando não há cartões; mantê-lo aberto após ação explícita e erro de cadastro.
- [x] Representar o estado de carregamento da listagem para não exibir o formulário antes de saber se já há cartões.
- [ ] Validar os novos estados visualmente/em teste instrumentado Android.
- [ ] Executar build Android e registrar resultado.
