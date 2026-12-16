# Tasks: pagamento de divulgação com cartão

- [x] Mapear contratos e regra de preço existentes no app e backend.
- [x] Criar DTOs validados para criação e consulta de pagamento.
- [x] Criar entidade/repositório e migration para pagamentos, snapshot, valores, situação e idempotência.
- [x] Incluir migration no changelog master.
- [x] Implementar serviço de pagamento: papel Empresa, carteira/cartão, ambiente global, recebedor da plataforma, total confiável e idempotência.
- [x] Implementar cliente Pagar.me Orders: cartão salvo, captura imediata, uma parcela, 100% ao recebedor da plataforma e tratamento seguro de resposta/erro.
- [x] Criar endpoints autenticados de pagamento e consulta de status.
- [x] Ligar o fluxo Android ao endpoint e preservar estado do rascunho em erro/pendência.
- [x] Remover a opção PIX/QR fictícios e apresentar estados de processando, pendente, pago e recusado.
- [x] Revisar logs, payloads e respostas para garantir que não há PAN, CVV, chave secreta ou erro bruto do provedor.
- [x] Validar `liquibase validate` e revisar `update-sql` para o banco local `hub_de_servicos`, schema `public`.
- [x] Aplicar as migrations locais autorizadas e validar inicialização do backend com Liquibase desabilitado somente nessa execução e Hibernate `validate` ativo.
- [x] Executar build Android e build backend; não executar testes que gravem em PostgreSQL nem cobrar cartão real.
- [x] Atualizar este arquivo com resultados reais de cada etapa e pendências do ambiente Pagar.me.

## Resultado da execução

- `liquibase validate`: sem erros. A prévia SQL mostrou somente a criação de `pagamento_anuncio` e, após a primeira inicialização identificar divergência de tipo, a migration corretiva de `hash_requisicao` para `VARCHAR(64)`.
- `liquibase update`: aplicados os changesets `20261213-pagamento-anuncio-cartao` e `20261213-pagamento-anuncio-hash-varchar` no banco `hub_de_servicos`, schema `public`.
- Backend iniciado com `--spring.liquibase.enabled=false`, Hibernate `ddl-auto=validate` ativo e porta aleatória. A inicialização final passou.
- Android: `./gradlew assembleDebug` passou. Backend: `mvn -DskipTests package` passou. Nenhum teste foi executado e nenhuma cobrança real foi feita.

## Pendências de validação externa

- O pedido real ao Pagar.me não foi enviado. Validar uma cobrança DEV requer chave secreta e recebedor DEV ativos, cartão salvo no mesmo ambiente e perfil da empresa com nome, e-mail e telefone válidos.
- O uso em aparelho/emulador não foi validado visualmente nesta execução; a validação Android foi por build.
- Esta etapa registra e consulta o pagamento. Ela ainda não dispara o push nem publica o banner após a aprovação.

## Diagnóstico da primeira cobrança de teste

- [x] Logar solicitação, ambiente e recebedor da plataforma no console do backend sem incluir dados do cartão ou credenciais.
- [x] Preservar status, código e detalhe seguro do Pagar.me nos logs e no retorno do pagamento; registrar stack trace e causa técnica quando existirem.
- [x] Deixar mensagens e protocolo do pagamento selecionáveis/copíaveis no app, inclusive quando a API responder com erro HTTP.
- [x] Compilar backend e Android para validar a instrumentação.
- [ ] Executar uma tentativa DEV no Android e correlacionar a mensagem e o protocolo com o console do Eclipse.

### Resultado desta rodada

- Android `./gradlew assembleDebug` e backend `mvn -DskipTests package` passaram; o JAR também subiu contra o banco local com Hibernate `validate`.
- Nenhuma chamada de cobrança foi enviada nesta rodada. A próxima tentativa DEV precisa ser feita no app com o backend atualizado rodando no Eclipse.
- Para correlacionar, a mensagem selecionável do app e o log do console mostram o mesmo protocolo. Os logs registram ambiente e `recebedorPlataforma`, sem corpo de requisição, PAN, CVV ou credenciais.

## Correção do recebedor da conta DEV

- [x] Conferir o log da tentativa reportada: o backend parou na validação local do recebedor, antes da chamada de criação do pedido Pagar.me.
- [x] Consultar em modo somente leitura o PostgreSQL local: `DEV_MODE=true`, conta DEV `ACTIVE`, e `stone.dev.recipientMaster` igual ao ID salvo da conta (`re_…`). Nenhuma chave secreta foi consultada.
- [x] Corrigir a validação para aceitar IDs `re_` e `rp_`, ambos já reconhecidos pelo parser de resposta do fluxo Core v5.
- [x] Atualizar a especificação e compilar o backend (`mvn -DskipTests package`: BUILD SUCCESS; testes ignorados).
- [ ] Repetir a tentativa pelo Android com o backend recompilado e confirmar o resultado do pedido na Pagar.me. Nenhuma cobrança foi enviada por esta execução.

### Diagnóstico e limite atual

- A conta local não estava ausente nem inativa. A validação do pagamento rejeitava `re_` porque aceitava somente `rp_`, embora o cadastro da conta e a configuração DEV estivessem sincronizados e aprovados.
- A próxima tentativa chegará ao endpoint de pedidos da Pagar.me. A aprovação da cobrança ainda depende da resposta do sandbox ao cartão/cadastro; não foi possível validar uma transação externa nesta execução.

## Corrigir customer sem documento

- [x] Analisar o log da tentativa DEV: customer foi atualizado, o pedido foi criado na Pagar.me e retornou `412` com `The customer Document is required`.
- [x] Confirmar a causa no fluxo: customers da carteira eram criados sem documento, e a atualização pré-pagamento preservava `document` apenas quando já existia na Pagar.me.
- [x] Completar `document`, `document_type` e `type` antes do pedido, buscando o `holder_document` do cartão selecionado na carteira Pagar.me quando o customer não tiver documento.
- [x] Não persistir nem registrar localmente o CPF/CNPJ obtido da carteira Pagar.me.
- [x] Atualizar a especificação e compilar o backend (`mvn -DskipTests package`: BUILD SUCCESS; testes ignorados).
- [ ] Repetir uma nova tentativa DEV no app e confirmar `paid` no retorno do Pagar.me.

### Resultado da correção

- A cobrança reportada não foi aprovada, embora a Pagar.me tenha criado o pedido. O cliente estava incompleto; o `customer_id` enviado referenciava um customer sem `document`.
- A correção atualiza o customer com os dados do documento do cartão selecionado antes de criar um novo pedido. Nenhuma cobrança foi enviada nesta execução; a confirmação externa permanece pendente de nova tentativa no app.

## Corrigir endereço de cobrança ausente

- [x] Diferenciar a nova resposta `billing.value is required` da falha anterior de documento do customer.
- [x] Consultar a referência atual da Pagar.me para criar endereço de customer e associá-lo ao cartão salvo.
- [x] Incluir coleta de endereço no pagamento Android, com máscara de CEP, busca ViaCEP e preenchimento manual quando a consulta não responder.
- [x] Enviar endereço no contrato do app e validar CEP, rua, número, bairro, cidade e UF no backend.
- [x] Associar o endereço ao cartão Pagar.me ativo antes da cobrança; reutilizar quando o cartão já tem o mesmo endereço.
- [x] Manter o endereço fora das tabelas, snapshots, hashes de idempotência e logs locais.
- [x] Atualizar esta especificação e verificar se há migrations necessárias (nenhuma: não houve mudança de persistência).
- [x] Executar builds do backend e Android sem rodar testes.
- [ ] Testar novamente a cobrança DEV pelo app e confirmar o resultado do pedido na Pagar.me.

### Diagnóstico e limite desta rodada

- O pedido anterior já passou pela validação do documento e falhou na validação seguinte: o cartão/customer não tinha endereço de cobrança associado. A documentação Pagar.me orienta associar `billing_address_id` ao cartão e requer endereço para análise antifraude.
- A implementação prepara e associa o endereço antes da cobrança. Build local não prova que a conta Pagar.me DEV aceite o endereço ou aprove o cartão; uma nova tentativa no app ainda é necessária e não deve reutilizar o pedido recusado.
- O endereço é transmitido do app ao backend e à carteira Pagar.me, mas não é incluído na entidade local de pagamento, snapshot, hash de idempotência ou logs.
- `mvn -Dmaven.test.skip=true package`: BUILD SUCCESS. `./gradlew assembleDebug`: BUILD SUCCESS. `git diff --check`: sem erros. Nenhum teste foi executado.
- Nenhuma migration foi criada ou aplicada porque não houve mudança de persistência. Nenhuma cobrança foi iniciada nesta execução.

## Corrigir alerta de endereço que não se atualiza

- [x] Rastrear por que um endereço preenchido continuava mostrando a dica de pendência.
- [x] Recalcular a validade do endereço e o estado do botão quando qualquer campo de endereço mudar.
- [x] Compilar o app Android (`./gradlew assembleDebug`: BUILD SUCCESS).
- [x] Tentar abrir o app no Android Studio para validar visualmente o fluxo.
- [ ] Reproduzir o preenchimento real em um dispositivo/emulador conectado e confirmar que a dica some e o botão habilita.
- [ ] Restaurar a compilação da suíte unitária Android, que está bloqueada por testes existentes para `FormaPagamentoAnuncio` e `PixFake`, tipos removidos do app atual.

### Resultado desta correção

- A causa era falta de observadores de texto nos campos de endereço. `atualizarResumo()` era chamada ao alterar push/banner/cartão, mas não ao digitar CEP, rua, número, complemento, bairro, cidade ou UF. Assim, a dica e a habilitação do botão permaneciam com o resultado calculado antes do preenchimento.
- A tela agora observa os sete campos e recalcula a validação imediatamente em cada alteração.
- A tentativa visual foi bloqueada pelo ambiente: Android Studio não apresentou dispositivo em “Running Devices” e o terminal do projeto mostrou `adb devices -l` sem dispositivos. O app chegou a instalar no Android Studio, mas não abriu em uma tela de dispositivo para reproduzir o formulário.
- `./gradlew testDebugUnitTest` não compilou a suíte: `AnuncioVagaTest.kt` referencia o parâmetro/tipo removido `FormaPagamentoAnuncio`, e `PixFakeTest.kt` referencia `PixFake`, que não existe mais no app. Esses erros são anteriores e independentes da atualização do alerta.

## Completar atualização do cartão e celebrar pagamento aprovado

- [x] Analisar o novo log: a criação do endereço funcionou e a Pagar.me recusou o `PUT /customers/{customer_id}/cards/{card_id}` porque `holder_name` era obrigatório e não estava no corpo.
- [x] Incluir o nome do titular devolvido no cartão ao atualizar o endereço de cobrança; validar o valor antes da chamada e não registrar dados sensíveis.
- [x] Adicionar tela Android de comemoração com animações e mensagem de que o marketing será feito em breve.
- [x] Navegar para a comemoração na criação ou consulta somente quando o status seguro retornado pelo backend for `PAGO`.
- [x] Atualizar a especificação e este plano; nenhuma mudança de persistência ou migration é necessária.
- [x] Compilar backend (`mvn -DskipTests package`) e Android (`./gradlew assembleDebug`) para verificar as alterações.
- [ ] Confirmar uma cobrança DEV com resultado `PAGO` no app; nenhuma transação deve ser iniciada pelo agente.
- [ ] Validar a apresentação e animação num dispositivo/emulador conectado.

### Diagnóstico desta rodada

- O erro novo é independente das falhas anteriores. A sequência já chegou ao endpoint de edição de cartão depois de criar o endereço de cobrança, mas o corpo do `PUT` continha apenas validade e `billing_address_id`; a Pagar.me respondeu HTTP 422 porque exigia `holder_name`.
- A correção reaproveita o `holder_name` devolvido pela carteira ao buscar o cartão e o inclui na edição. Se o provedor não devolver um nome válido, o backend interrompe a operação com mensagem segura antes de fazer o `PUT`.
- A tela de comemoração depende exclusivamente do status `PAGO`; status pendentes e recusados não geram mensagem de sucesso. A confirmação da cobrança exige nova tentativa DEV feita pelo usuário no app.
- `mvn -DskipTests package`: BUILD SUCCESS; os testes foram ignorados. `./gradlew assembleDebug`: BUILD SUCCESS. `git diff --check`: sem erros. Nenhuma migration foi criada ou aplicada.
- A validação de interface e animação em dispositivo/emulador permanece pendente: `adb devices -l` não conseguiu iniciar o daemon porque o ambiente bloqueou a abertura do socket local. A confirmação de uma transação DEV também depende de nova tentativa feita pelo usuário; esta execução não iniciou uma cobrança.

## Reutilizar endereço do perfil no pagamento

- [x] Remover os campos de endereço do formulário `EncontrarTrabalhadorView` e mostrar resumo do endereço salvo com atalho para `Meu Cadastro`.
- [x] Incluir CEP, logradouro, número, complemento, bairro, cidade e UF no cadastro Android, com máscara/busca ViaCEP e validação de completude.
- [x] Estender os contratos de perfil do app e backend para ler e gravar o endereço de cobrança sem incluí-lo no payload do pagamento.
- [x] Persistir os campos no cadastro do usuário e proteger a coluna com constraint que aceita somente endereço vazio ou completo.
- [x] Preservar as seleções do anúncio ao navegar para `Meu Cadastro`; após salvar, retornar para `EncontrarTrabalhadorView` com o perfil atualizado.
- [x] Fazer o backend obter e validar o endereço persistido antes de preparar o cartão e a cobrança.
- [x] Validar o changelog (`liquibase validate`), revisar a prévia isolada (`update-sql`) e aplicar a migration de endereço em `hub_de_servicos/public`.
- [x] Compilar backend (`mvn -DskipTests package`) e Android (`./gradlew assembleDebug`); não executar testes.
- [ ] Inicializar backend com Hibernate `validate`; foi adiado para não aplicar mudanças de persistência do fluxo PIX, que está sendo desenvolvido em paralelo pelo usuário.
- [ ] Confirmar visualmente que o formulário não aparece na tela de pagamento e que o retorno de `Meu Cadastro` preserva o anúncio.

### Critérios desta alteração

- `EncontrarTrabalhadorView` não contém campos editáveis de CEP/rua/número/complemento/bairro/cidade/UF.
- Um perfil sem endereço completo exibe o botão `Completar em Meu Cadastro` e não habilita o pagamento.
- Salvar um endereço válido em `Meu Cadastro` persiste os campos no perfil, retorna ao fluxo de anúncio e não exige preenchê-los de novo.
- O backend ignora qualquer endereço no corpo do pagamento e sempre usa o endereço carregado do usuário autenticado.
- Usuários sem endereço recebem resposta de validação que orienta completar `Meu Cadastro`; nenhum pedido Pagar.me é criado.

### Resultado de validação desta alteração

- `liquibase validate`: sem erros. A prévia completa do changelog também identificou um changeset PIX pendente, então a prévia e a aplicação desta alteração foram isoladas em `usuario/endereco-cobranca.xml`; somente os sete campos e o check constraint do endereço foram aplicados no banco local.
- O destino foi confirmado como `hub_de_servicos/public`. Nenhum changeset PIX foi aplicado.
- `mvn -DskipTests package`: BUILD SUCCESS. `./gradlew assembleDebug`: BUILD SUCCESS. Nenhum teste foi executado.
- A validação de inicialização do backend e a reprodução visual em dispositivo/emulador permanecem pendentes nesta rodada.
