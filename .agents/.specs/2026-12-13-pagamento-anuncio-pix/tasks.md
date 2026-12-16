# Tasks: pagamento de divulgação por PIX

- [x] Confirmar ambiente global, conta receptora única e `recipientMaster` no PostgreSQL local.
- [x] Criar DTOs validados de criação e resposta da cobrança PIX.
- [x] Criar entidade, repositório e migration `pagamento_anuncio_pix`.
- [x] Incluir a migration no changelog master.
- [x] Implementar persistência transacional com idempotência, bloqueio por usuário e expiração.
- [x] Implementar cliente Pagar.me Orders para PIX com split e tratamento seguro de erro.
- [x] Implementar serviço de criação, consulta e webhook idempotente.
- [x] Criar endpoints autenticados e webhook público; liberar as rotas no `SegurancaWeb`.
- [x] Adicionar testes unitários do cliente e teste de integração do fluxo.
- [x] Atualizar o README do backend.
- [x] Validar changelog, revisar SQL, aplicar a migration local e iniciar com Hibernate `validate`.
- [x] Executar os testes e o build do backend.

## Resultado da execução

- `liquibase validate` e `liquibase update-sql` revisados; changeset `20261213-pagamento-anuncio-pix` aplicado em `hub_de_servicos/public`.
- `PerfilAppPostgresTest` iniciou o contexto com `ddl-auto: validate` e passou 7/7, confirmando o mapeamento da nova tabela.
- Backend iniciado com `spring-boot:run` no perfil `local`, Liquibase desabilitado e `ddl-auto: validate`; `Started HubDeServicosApplication` sem erro de schema.
- `ClientePedidosPagarmePixTest` 3/3 e `PagamentoPixServiceTest` 5/5 passando.
- `PagamentoPixAppPostgresTest` 2/2 passando, cobrindo criação, polling, webhook, idempotência e isolamento por usuário/papel.
- `MapeamentoPersistenciaTest` atualizado para 28 entidades e passando.
- `mvn test`: 121 testes, 45 ignorados (integrações PostgreSQL sem `TESTE_APP_POSTGRES`). Falhas remanescentes fora do escopo: `ContratosCompatibilidadeTest` 2 falhas (baseline do campo `enderecoCobranca` adicionado por trabalho concorrente e `preservaValidacaoDosElementosDeListasEMapasSemExporValoresWriteOnly`) e `ClienteRecebedorPagarmeTest` 11 erros por NPE do `StoneVO`, todas preexistentes.

## Ativar PIX no Android e fechar lacunas

- [x] Conferir o fluxo de cobrança PIX do backend, a regra global `DEV_MODE` e o recebedor único `recipientMaster`.
- [x] Validar dígitos verificadores de CPF/CNPJ no backend e validar os dados obrigatórios do perfil antes da chamada à Pagar.me.
- [x] Completar o customer Pagar.me com o endereço de cobrança persistido no perfil, sem enviar endereço no payload do app nem persistir documento na cobrança.
- [x] Adicionar no Android a escolha de cartão ou PIX para contas Empresa, preservando a exigência de cartão somente no método de cartão.
- [x] Adicionar CPF/CNPJ mascarado no cadastro do usuário e usar o valor salvo ao gerar PIX, além de QR/código copia e cola, consulta do status e navegação de sucesso apenas após `PAGO`.
- [x] Atualizar os testes de contrato e validação do Android e os testes unitários do cliente/serviço PIX do backend.
- [x] Atualizar esta especificação e a especificação de pagamento por cartão.
- [x] Validar Liquibase e a prévia SQL; confirmar que a migration PIX já está aplicada em `hub_de_servicos/public` e não há changesets pendentes.
- [x] Construir o Android e o backend, executar os testes unitários PIX e iniciar o backend com `ddl-auto:validate`.
- [ ] Validar a tela e o uso dos campos no emulador. O teste instrumentado compila, mas o processo do app recebeu ANR durante a inicialização antes que qualquer caso de teste fosse iniciado.
- [ ] Confirmar uma cobrança real de DEV e a entrega/confirmação do webhook; nenhuma cobrança foi iniciada nesta execução.

### Resultado desta etapa

- Lacuna encontrada no backend: o customer enviado ao pedido PIX não incluía o endereço de cobrança salvo no perfil, e a validação do documento conferia apenas o tamanho. Agora o backend reutiliza o endereço de `Meu Cadastro` e valida CPF/CNPJ pelos dígitos verificadores antes de chamar o provedor.
- A tela Android agora permite empresa sem cartão salvo escolher PIX, informa CPF/CNPJ com máscara, mostra o QR/código copia e cola retornados, permite consultar a cobrança e navega à comemoração somente quando o backend confirma `PAGO`. O pagamento continua destinado exclusivamente ao `recipientMaster` do ambiente global.
- Android: `assembleDebug` passou; `testDebugUnitTest --rerun-tasks` passou com 65 testes, 0 falhas e 1 ignorado. O alvo instrumentado compilou, mas `connectedDebugAndroidTest` terminou sem iniciar testes: o ActivityManager registrou `ANR ... failed to complete startup` e encerrou o processo do app no emulador.
- Backend: `mvn -DskipTests package` passou; `ClientePedidosPagarmePixTest` e `PagamentoPixServiceTest` passaram (8 testes). `liquibase validate` passou e `update-sql` não encontrou alterações pendentes. A migration PIX já constava no histórico local. O backend iniciou contra `hub_de_servicos/public` com Hibernate `ddl-auto:validate`.
- A resposta do provedor, a leitura da imagem QR remota e a confirmação end-to-end de uma cobrança/webhook DEV não foram verificadas por uma transação real nesta etapa.

## Corrigir fechamento ao digitar CPF no PIX

- [x] Capturar e analisar o logcat informado pelo emulador.
- [x] Remover a máscara manual que substituía o texto sem proteção contra reentrada no `TextWatcher`.
- [x] Reutilizar a máscara dinâmica CPF/CNPJ já protegida contra reentrada e manter a persistência local dos dígitos apenas quando mudarem.
- [x] Cobrir CPF/CNPJ parcial, completo, transição, colagem com formatação, letras e limite de 14 dígitos em teste unitário.
- [x] Executar a suíte unitária Android sem cache e compilar o APK.
- [ ] Confirmar digitação ao vivo no teste instrumentado: o APK de teste compilou, mas o emulador registrou ANR do processo do app durante a inicialização e o runner reportou `Process crashed` antes de executar qualquer caso.

### Diagnóstico e validação

- O logcat mostrou `java.lang.StackOverflowError` na thread principal, repetindo a sequência `afterTextChanged` → `Editable.replace` na linha que aplicava a máscara PIX. A substituição disparava o mesmo listener recursivamente.
- A correção usa `MascaraCartao.documento` e `aplicarMascaraDocumentoCartao`, que têm uma trava de reentrada e mantêm o cursor. O listener da tela agora só atualiza estado/resumo quando os dígitos realmente mudam.
- `./gradlew testDebugUnitTest --rerun-tasks`: 66 testes, 0 falhas, 1 ignorado. `./gradlew assembleDebug` e `compileDebugAndroidTestKotlin` passaram. O teste instrumentado foi tentado; o ActivityManager registrou `ANR ... failed to complete startup`, a ferramenta reportou 0 testes e `Instrumentation run failed due to Process crashed`, então a digitação visual nesta execução não foi confirmada.
- Nenhuma alteração de backend ou banco foi necessária.

## Trocar PIX pendente para cartão de crédito

- [x] Permitir que a tela ofereça a troca de PIX para cartão quando houver cobrança pendente.
- [x] Adicionar confirmação explícita no app antes de cancelar o QR PIX atual.
- [x] Criar endpoint autenticado para cancelar PIX e consultar o pedido antes e depois da chamada ao provedor.
- [x] Persistir o estado `CANCELADO` e bloquear pagamento cruzado enquanto houver cobrança de outro método aberta.
- [x] Preservar o estado original quando a confirmação de cancelamento falhar ou ficar inconclusiva.
- [x] Atualizar esta especificação, o README do backend e o changelog Liquibase.
- [x] Validar a sintaxe do changeset com Liquibase e revisar a prévia SQL offline.
- [x] Confirmar a conexão local `hub_de_servicos/public`, aplicar a migration e iniciar o backend com Hibernate `validate`.
- [x] Compilar o backend e o Android. Validação visual no emulador não foi executada.
- [x] Definir a primeira sugestão de envio de push para dez minutos à frente quando ainda não houver data.

### Resultado

- `liquibase validate` passou no changelog master; `update-sql` mostrou apenas a troca da constraint de status, incluindo `CANCELADO`.
- A migration foi aplicada em `hub_de_servicos/public`; a linha do changeset foi confirmada no histórico do Liquibase e a constraint ativa contém `CANCELADO`.
- O backend iniciou com Liquibase desabilitado e `ddl-auto:validate` contra o mesmo banco, na porta efêmera 55296; encerrou normalmente após a validação.
- `mvn -DskipTests package` e Android `./gradlew assembleDebug` passaram. Nenhuma suíte de testes ou validação visual foi executada nesta etapa.

## Usar o CPF/CNPJ do perfil no PIX, confirmar a troca pelo estado da cobrança e sugerir horário do banner

- [x] Atualizar a especificação: guardar CPF/CNPJ válido em Meu Cadastro e removê-lo do contrato de criação do PIX.
- [x] Incluir `documento_pagador` nullable em `usuario`, com constraint de formato, e expor/atualizar o campo pelo contrato de perfil.
- [x] Implementar máscara CPF/CNPJ em Meu Cadastro, validação de dígito verificador e persistência em dígitos; remover entrada editável do formulário PIX e direcionar para o cadastro quando faltar documento.
- [x] Fazer o backend buscar e validar o documento do perfil autenticado antes de criar a cobrança Pagar.me.
- [x] Consultar diretamente a cobrança PIX no Pagar.me após pedir cancelamento e liberar cartão somente diante de estado terminal confirmado; mostrar ao usuário a resposta detalhada quando a troca não puder ser confirmada.
- [x] Sugerir para o banner o primeiro horário de 10 minutos à frente, igual ao push.
- [x] Atualizar os contratos e fixtures existentes para não enviarem CPF/CNPJ junto ao pedido PIX.
- [x] Validar `liquibase validate` e `update-sql`, confirmar o destino local autorizado, aplicar a migration e iniciar o backend com Hibernate `validate`.
- [x] Compilar backend e Android e validar a compilação dos fontes de teste, sem executar suítes de testes.
- [ ] Validar visualmente no Android o cadastro do documento e o comportamento da troca PIX→cartão, se um emulador funcional estiver disponível.

### Resultado desta etapa

- A migration `20261215-usuario-documento-pagador` foi validada e aplicada em `hub_de_servicos/public`. A presença da coluna e do changeset no histórico foi confirmada.
- `mvn -DskipTests package` passou, incluindo a compilação dos fontes de teste. Nenhum teste foi executado.
- `./gradlew assembleDebug compileDebugUnitTestKotlin compileDebugAndroidTestKotlin` passou. Nenhum teste foi executado.
- Backend iniciado com Liquibase desabilitado, perfil `local` e Hibernate `ddl-auto:validate`; `Started HubDeServicosApplication` confirmou o schema. A porta 8080 estava ocupada, então a validação final usou porta aleatória e o processo foi encerrado normalmente.
- A validação visual ao vivo no emulador ainda não foi realizada nesta etapa.
