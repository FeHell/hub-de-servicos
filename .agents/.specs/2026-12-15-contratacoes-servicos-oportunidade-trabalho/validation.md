# Validação: contratações de serviços e oportunidade de trabalho

**Alternância entre PIX e cartão validada em 17/12/2026 com respostas simuladas.** Segue pendente a verificação da imagem de QR Code e do cancelamento com resposta real da Pagar.me.

## Alternância entre PIX e cartão

- O Android retinha o PIX aberto ao mudar para cartão. O seletor bloqueava a volta e o backend recuperava um PIX pendente mesmo com outra chave, tanto no serviço quanto no registro transacional.
- Os APKs debug e de instrumentação foram gerados. Passaram 20 testes JVM em `PagamentoPixTest`, `PagamentoPixApiTest`, `PagamentoAnuncioApiTest`, `AnuncioVagaTest` e `StringsAnuncioTest`. A cobertura inclui pagamentos concluídos, envio em curso e cartão submetido sem resultado definitivo.
- Passaram os três testes de `PagamentoPixInstrumentedTest` em uma cópia temporária do Pixel 8 Pro API 35 com o runner legado, acionado por classe via ADB. Na primeira execução, duas asserções comparavam texto selecionável diretamente com String. A verificação passou a comparar o conteúdo com `toString()`.
- O teste de alternância acionou os controles da view e o modelo de autenticação com API simulada. As quatro seleções de PIX, incluindo o toque no PIX já selecionado e duas voltas do cartão, produziram quatro chaves distintas. A repetição por HTTP 401 usou a chave original. As quatro consultas usaram os respectivos IDs, sem nova geração. A troca para cartão limpou a referência e a cobrança da tela.
- Os nove testes de `mvn -q -Dtest=PagamentoPixServiceTest test` passaram com repositórios e provedor simulados. O Mockito exigiu execução fora do sandbox para iniciar o agente da JVM. Foram conferidos o registro de um novo PIX com outro pendente, o reuso da mesma chave, o cancelamento pelo ID anterior e as falhas de busca ou cancelamento sem interromper a próxima tentativa.
- Sem alterações de entidade ou schema, sem migration e sem acesso ao PostgreSQL. Não houve inicialização do backend, cobrança externa nem inspeção visual de uma imagem real. O teste de interface verificou a seleção e o texto do código copia e cola.

## Critérios e evidências

| Critério | Resultado | Evidência |
| --- | --- | --- |
| Validação única de jornada no backend | Passou | `JornadaTrabalhoValidadorTest` com 8 testes: modalidades, obrigatórios, término opcional na data específica, término obrigatório no intervalo, `dataFim >= dataInicio`, `horaFim != horaInicio`, virada de meia-noite, passado em `America/Sao_Paulo`, duplicata exata e máximo 31. |
| Payload de cartão e PIX com jornadas | Passou | `PagamentoPixServiceTest` (7 testes), testes de contrato dos DTOs/hash/snapshot (`AnuncioVagaTest`/payload Android) e `OportunidadeFluxoPostgresTest` cobrindo cartão e PIX com jornadas. Rejeição de reuso de idempotência com conteúdo diferente coberta nos testes de pagamento. |
| Migration e mapeamento | Passou | `liquibase validate` sem erros; changeset `20261215-oportunidade-servicos-contratados` consta em `databasechangelog` como `EXECUTED` e as tabelas `oportunidade_trabalho`, `oportunidade_vaga`, `oportunidade_jornada` e `servico_contratado` existem em `hub_de_servicos.public`; `MapeamentoPersistenciaTest` (1 teste) valida 32 entidades; backend iniciado com perfil `local`, Liquibase habilitado e `ddl-auto=validate` sem divergência de schema. |
| Persistência só após `PAGO` | Passou | `OportunidadeFluxoPostgresTest` (4 testes, PostgreSQL local): cartão `PAGO` e PIX `PAGO` materializam oportunidade/serviços; `PROCESSANDO`, `PENDENTE`, `RECUSADO`, `EXPIRADO`, `ERRO` e `INDETERMINADO` não materializam. |
| Atomicidade e falha | Passou | Teste integrado força falha na gravação da contratação e confirma rollback do status do pagamento; nova tentativa conclui sem duplicar. |
| Idempotência e não duplicidade | Passou | Repetição de consulta/webhook e tentativa concorrente simbólica não criam segunda oportunidade nem serviços duplicados; constraints únicas e bloqueio por usuário verificados no teste integrado. |
| Conteúdo dos serviços | Passou | Teste com múltiplas datas de push e múltiplos períodos de banner: um `PUSH` por data, um `BANNER` por período, valores do snapshot, agendamentos coerentes e situação inicial `PAGO`/`PENDENTE`. |
| Cópia de vagas e localização | Passou | Teste integrado confirma snapshot independente de alteração posterior do perfil da empresa. |
| Endpoints de leitura do app | Passou | Teste integrado confirma lista e detalhe restritos à empresa/aplicação e 404 para outro usuário/outro papel. |
| Endpoints administrativos | Passou | Teste integrado confirma pesquisa paginada, filtros combinados, período inclusivo em `America/Sao_Paulo`, ordenação determinística, total, detalhe completo, 404, `Cache-Control: no-store` e restrição a `PLATAFORMA_ADMINISTRAR`. |
| Contrato e resumo da listagem administrativa | Passou | Teste integrado confirma data, empresa, vagas, quantidade/modalidades das jornadas, quantidades de push/banner, valor total e situação agregada incluindo `MISTA`. |
| Detalhe administrativo completo | Passou | Teste integrado confirma empresa, aplicação, vagas, localização, jornadas, cada serviço e campos persistidos do pagamento de cartão e de PIX, sem `dados_anuncio` bruto nem documento. |
| Front: menu e rotas | Passou | `MenuLateral.test.ts` confirma "Marketing > Oportunidades de trabalho", rota inicial `marketing/oportunidades`, detalhe interno `marketing/oportunidades/:id` e permissão `PLATAFORMA_ADMINISTRAR`. |
| Front: pesquisa e paginação | Passou | `OportunidadesPesquisa.test.ts` confirma filtros na URL, limpar, página de 20 itens, total, anterior/próxima, proteção contra resposta fora de ordem, estados de carregando/erro/vazio e período inválido. |
| Front: listagem e detalhe | Passou | `OportunidadeDetalhe.test.ts` e `OportunidadesPesquisa.test.ts` confirmam colunas acordadas, link de detalhe preservando query, seções do detalhe, formatação BRL/`America/Sao_Paulo`, QR/código PIX recolhível e ausência de JSON bruto. |
| Front: build e qualidade | Passou com ressalvas pré-existentes | `npm run typecheck` e `npm run build` com sucesso. Vitest dos arquivos da atividade: 9 testes passando (`MenuLateral.test.ts`, `OportunidadesPesquisa.test.ts`, `OportunidadeDetalhe.test.ts`). ESLint e Prettier individuais dos arquivos novos/alterados passaram. `npm test` completo, `npm run lint` e `npm run format:check` ainda falham apenas em arquivos pré-existentes não alterados (`UsuarioFormulario.test.ts`, `EnderecoCredenciamentoFormulario.vue`, `ParametrosAnuncioFormulario.vue` e `SistemaPagina.vue`). |
| Formulário Android | Passou | `./gradlew assembleDebug testDebugUnitTest`: 76 testes executados, 0 falhas, 0 erros, 1 ignorado. Novos/atualizados: `JornadaTrabalhoTest` (8), `PagamentoAnuncioApiTest` (1), `StringsAnuncioTest` (1), `PagamentoPixApiTest`, `AnuncioVagaTest` (9), `PagamentoPixTest` (3). Compilação de `androidTest` (`compileDebugAndroidTestKotlin`) passou. |
| Sugestão de +10 minutos em push/banner | Passou | Teste unitário com relógio fixo em `America/Sao_Paulo`; validação visual no emulador em `16/12/2026 10:03` exibiu sugestão `16/12/2026 às 10:13` para push e banner. Escolhas existentes preservadas e backend mantém validação de data futura. |
| Botão "Concluir" | Passou | `StringsAnuncioTest` e validação visual anterior no emulador: etapa 3 de 3 exibe **Concluir** no lugar de "Continuar para o pagamento"; no cartão, a cobrança continua sendo solicitada apenas ao confirmar. |
| Modal "Adicionar jornada" (título, margens, cartões de escolha e switch) | Pendente visual | Implementação revisada no código e compilada; não foi possível exibir a tela do Pixel no Android Studio nesta sessão. |
| Transição entre etapas | Pendente visual | Implementação usa deslize com fade, direção inversa ao voltar e respeita animações desativadas; compilação passou, movimento ainda não inspecionado no dispositivo. |
| Seleção PIX e QR Code | Implementado; validação visual pendente | O app pede a imagem ao novo endpoint autenticado do backend. O backend valida usuário/aplicação/ambiente e busca a imagem na Pagar.me com a chave secreta, sem cache e com validação do domínio/caminho do QR. A compilação passou; a resposta real da Pagar.me e a exibição no emulador ainda não foram exercitadas. |
| PIX → cartão | Implementado; validação real pendente | A troca não pede confirmação. Ao iniciar a cobrança com cartão, o backend identifica qualquer PIX aberto do usuário/aplicação e agenda tentativa de cancelamento independente; a resposta não espera essa chamada. Se falhar/inconclusivo, o cartão segue com nova idempotência e o PIX fica sujeito à expiração automática. O bloqueio cruzado no registro de cartão foi removido. Build passou; resposta real da Pagar.me não foi exercitada. |
| Sem regressão de escopo | Passou | Revisão confirma ausência de scheduler/disparo real, publicação real, menu lateral Android, backfill e alteração de preços/monetização. |

## Execução

### Backend

- `mvn -q -DskipTests compile` — sucesso.
- `mvn -q -DskipTests package` — sucesso (`target/hub-de-servicos-backend-1.0.0-SNAPSHOT.jar`).
- `liquibase validate` — sucesso, "No validation errors found".
- Migration aplicada em `hub_de_servicos/public` (`20261215-oportunidade-servicos-contratados`, `EXECUTED`).
- `java -jar target/hub-de-servicos-backend-1.0.0-SNAPSHOT.jar --spring.profiles.active=local --server.port=8081` — aplicação iniciada com Liquibase habilitado e `ddl-auto=validate`, sem erro de schema.
- `JornadaTrabalhoValidadorTest` — 8/8.
- `PagamentoPixServiceTest` — 7/7.
- `MapeamentoPersistenciaTest` — 1/1.
- `OportunidadeFluxoPostgresTest` (`TESTE_APP_POSTGRES=true`, PostgreSQL local) — 4/4.
- Observação: `mvn test` completo possui falhas pré-existentes fora do escopo em `ContratosCompatibilidadeTest` e `ClienteRecebedorPagarmeTest`, não alterados nesta atividade.

### Front

- `export PATH="/Users/fernandoluciooliveira/.nvm/versions/node/v24.22.3/bin:$PATH"` usado para Node 24.
- `npm run typecheck` — sucesso.
- `npm run build` — sucesso.
- Vitest dos arquivos da atividade: 9 testes passando.
- ESLint e Prettier individuais dos arquivos novos/alterados — sucesso.
- Validação visual administrativa no navegador: **não concluída** por indisponibilidade de conta administrativa local/credenciais e de backend Spring na porta padrão (a porta 8080 estava ocupada por outro projeto Jetty). A interface foi validada por testes de componente e build; nenhuma falha foi mascarada.

### Android

- `./gradlew assembleDebug testDebugUnitTest` — sucesso (76 testes, 0 falhas, 1 ignorado).
- `./gradlew compileDebugAndroidTestKotlin` — sucesso.
- `./gradlew connectedDebugAndroidTest` — não executou testes (0 testes, processo de instrumentação encerrado com crash); limitação do runner `android.test.InstrumentationTestRunner` no emulador API 35, não relacionada às asserções adicionadas.
- Validação visual/manual no emulador `Pixel_8_Pro_API_35` (`emulator-5554`) com APK debug apontado temporariamente para backend local na porta 8081 e conta de teste criada em `empresa.visual@example.test`:
  - etapa 1/3 "Trabalho" com progresso e seção "Jornada de trabalho" após as vagas;
  - modal "Nova jornada" exibindo somente campos de `Data específica` e, ao alternar, somente campos de `Intervalo de datas`;
  - jornada adicionada e listada; botão "Continuar" habilitado;
  - etapa 2/3 "Divulgação" com sugestões de push e banner para agora + 10 minutos (`10:03` → `10:13`);
  - etapa 3/3 "Pagamento" com total, resumo e botão **Concluir**.
- Capturas de tela da validação visual em `/tmp/hub-shots/` (evidência temporária de ambiente, não versionada).
- Refinamentos Android de 17/12: `./gradlew :app:assembleDebug :app:compileDebugAndroidTestKotlin` — sucesso; compilação do código principal e das fontes instrumentadas concluída, sem executar testes.
- Correção PIX/cartão e imagem QR em 17/12: `./gradlew :app:assembleDebug :app:compileDebugAndroidTestKotlin` — sucesso; `mvn -q -DskipTests compile` — sucesso. Não executados testes, nem criação de cobrança real ou consulta autenticada de imagem.
- Tentativa visual de 17/12: habilitei no Android Studio “Launch in the Running Devices tool window” e “Open the Running Devices tool window when launching an app”. A consulta autorizada `adb devices -l` reconheceu `emulator-5554`, e o Android Studio concluiu a instalação, mas o painel **Running Devices** permaneceu vazio e o Device Manager não expôs a tela do Pixel pela automação nesta sessão. Por isso, o modal, o movimento entre etapas, a resposta PIX/QR e a troca PIX → cartão ainda não foram validados visualmente/funcionalmente no emulador.

## Divergências e limitações

- Falhas pré-existentes do front em arquivos não tocados: `UsuarioFormulario.test.ts` (3 testes, campo de login comentado no componente), `EnderecoCredenciamentoFormulario.vue` (lint) e `ParametrosAnuncioFormulario.vue`/`SistemaPagina.vue` (format:check).
- Falhas pré-existentes do backend em `ContratosCompatibilidadeTest` (2) e `ClienteRecebedorPagarmeTest` (11).
- A execução anterior da suíte completa via Gradle falhou no runner legado. A execução direcionada da classe de PIX por ADB funcionou no emulador API 35 em 17/12.
- Validação visual da tela administrativa no navegador depende de backend/credenciais administrativas locais; não foi possível concluir sem esses acessos.
- Durante a validação visual Android, o `BuildConfig` foi gerado temporariamente com `hubApiUrl=http://10.0.2.2:8081`; ao final, o build padrão deve ser regerado com a URL padrão (`8080`).
- A inspeção visual anterior cobriu o fluxo de jornadas e as três etapas antes dos refinamentos de layout, animação, seleção automática de PIX e cancelamento em background feitos em 17/12; ela não comprova o comportamento novo.

## Fora desta validação

- Disparo real de push, publicação real de banner e execução dos serviços contratados.
- Pagamento real em produção ou homologação.
- Teste visual do menu lateral do app Android, que não foi implementado nesta atividade.
- Edição, exclusão ou cancelamento de oportunidades pela tela administrativa, que não fazem parte do escopo.

## Evolução 17/12/2026 — PIX antecipado, estorno administrativo e indicativo de geração no Android

- **PIX antecipado**: `PagamentoAnuncioPixPersistencia.registrar` materializa oportunidade/vagas/jornadas/serviços na geração do QR Code com `situacao_pagamento = PENDENTE` (`ContratacaoOportunidadeService.registrarPix`); a confirmação por consulta/webhook promove para `PAGO` sem duplicar (`confirmarPix` idempotente), e pagamento sem registro antecipado continua criando já `PAGO`. Snapshot legado sem jornadas não materializa.
- **Migration**: changeset `20261217-servico-contratado-pagamento-pendente` em `anuncio/servico-contratado-pagamento-pendente.xml`, incluído no `db.changelog-master.xml`. `liquibase validate` sem erros e prévia `update-sql` conferida (único changeset pendente); aplicado somente em `hub_de_servicos/public` via CLI (`liquibase update`, 1 changeset) e constraint confirmada no banco. Inicialização validada com `ddl-auto=validate` e Liquibase desabilitado somente nessa subida (ver log da sessão).
- **Estorno administrativo**: `POST /api/v1/admin/marketing/oportunidades/{id}/estorno` (`PLATAFORMA_ADMINISTRAR`, `no-store`) estorna apenas pagamento `PAGO` via `DELETE /charges/{id}` da Pagar.me no ambiente global `DEV_MODE` (409 para não `PAGO`/ambiente divergente sem chamar o provedor; 502 se o provedor não confirmar) e marca pagamento e serviços `ESTORNADO`. No cartão, a cobrança é obtida consultando o pedido (`PedidoRemoto.idCobranca`). Front exibe o botão somente para `PAGO`, com diálogo de confirmação (`DialogoBase`/`BotaoBase`), erro `role=alert` e atualização apenas após a resposta.
- **Indicativo Android**: ao escolher PIX, enquanto `carregando && pagamento == null`, a seção do QR Code fica visível com `ProgressBar` indeterminado + texto `pix_gerando` ("Gerando PIX…", com `announceForAccessibility`) e o botão principal exibe o mesmo rótulo desabilitado.
- **Testes**: backend unitários novos/alterados verdes (`ClientePedidosPagarmePixTest` 6, `PagamentoPixServiceTest` 9, `AdministracaoOportunidadeServiceTest` 5); suíte completa `mvn test` com 148 testes e apenas as falhas pré-existentes já registradas (`ContratosCompatibilidadeTest` 2, `ClienteRecebedorPagarmeTest` 11; 52 ignorados sem PostgreSQL). `OportunidadeFluxoPostgresTest` (7) + `PagamentoPixAppPostgresTest` (2) verdes em schema isolado clonado (`TESTE_POSTGRES_SCHEMA=teste_fluxo`, descartado ao final) — na primeira execução em `public` compartilhado, 3 asserções de `total` falharam por oportunidades de testes/dados locais preexistentes, sem relação com as regras novas. Front: `typecheck` e `build` verdes; Vitest completo 64 passaram e 3 falharam (`UsuarioFormulario.test.ts`, pré-existente); ESLint/Prettier dos arquivos alterados verdes após formatação; detalhe 6/6. Android: `:app:testDebugUnitTest --tests PagamentoPixTest`, `:app:compileDebugAndroidTestKotlin` e `:app:assembleDebug` verdes; `PagamentoPixInstrumentedTest` completa (4 testes, incluindo o novo do indicativo) verde no emulador `Pixel_8_Pro_API_35` via `connectedDebugAndroidTest` por classe.
- **Limitações**: nenhum estorno/QR real foi executado na Pagar.me (provedor mockado nos testes); a inspeção visual do diálogo administrativo no navegador e a aparência do spinner em uso manual com backend real não foram capturadas nesta sessão — o indicativo Android foi verificado por teste instrumentado em emulador, não por screenshot manual.
