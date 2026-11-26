# Plano — credenciamento e tokenização de cartões Android

## Estratégia técnica

### Credenciamento/data

`ApresentacaoCredenciamento.de(recebedor)` e `RecebedorCredenciamento.aprovado` já identificam `CRIADO`/`ACTIVE`. Fazer `SituacaoCredenciamentoView` não apresentar consulta nesse estado e fazer `CredenciamentoView.formulario` não apresentar “Próxima etapa” se aprovado; preservar as outras ações.

O campo hoje desabilita teclado e abre `DatePickerDialog` ao tocar no input. Habilitar digitação `dd/MM/aaaa`, converter data completa/real para ISO no rascunho, conservar tratamento de vazio e não salvar conteúdo parcial/inválido como ISO. Colocar ícone vetorial à direita no `EditText` e tratar o toque no limite do drawable para abrir o calendário; preservar foco/cursor e acessibilidade.

### Tokenização/carteira

`Tela.CARTAO_CREDITO` já exige papel Empresa; `CartaoCreditoView` é placeholder e aceita summaries de cartões, mas o modelo não carrega estado de carteira. Não há API nem entidade backend para cartões.

Fluxo proposto:

1. Android consulta endpoint autenticado com ambiente e chave pública correspondente (`ConfiguracoesExternasService` já guarda public/secret keys Stone por ambiente). Secret key nunca é devolvida.
2. Android envia os dados abertos diretamente a `POST https://api.pagar.me/core/v5/tokens?appId={publicKey}`, somente com `Content-Type` e sem autorização. As chaves de teste e produção selecionam a conta no mesmo endpoint.
3. Android envia o token de uso único (`token_...`) à API Hub. Backend confirma a aplicação e identidade via `AutenticacaoService`, valida perfil Empresa, encontra/cria o customer interno daquele usuário/aplicação/ambiente e envia o token a `POST /customers/{customer_id}/cards` com segredo Pagar.me.
4. Backend persiste o ID de cartão e metadados seguros (bandeira e últimos quatro dígitos) em entidades/repos existentes e entrega a lista à tela, sem reter token temporário. A API consultada não define cartão principal neste fluxo, então a interface não inventa essa indicação. Cada adição repete a tokenização.

As referências oficiais descrevem token como expira em 60s e uso único ([criar token](https://docs.pagar.me/reference/criar-token-cart%C3%A3o-1)), envio dos dados diretamente ao endpoint público ([tokenização](https://docs.pagar.me/reference/tokeniza%C3%A7%C3%A3o-1)) e uso do token na criação do cartão na carteira V5 ([criar cartão](https://docs.pagar.me/reference/criar-cart%C3%A3o)). A API de customers informa que email é único e pode vincular dados a customer existente ([criar cliente](https://docs.pagar.me/reference/criar-cliente-1)); evitar essa chave compartilhada e usar vínculo server-side + code interno, validando campos mínimos da criação.

Adicionar tabelas para vínculo (`id_usuario`, `id_aplicacao`, ambiente, customer ID) e cartões (ID do provedor, bandeira, últimos quatro e timestamp), com constraints únicos. Não guardar token efêmero, PAN/CVV ou logs de corpo do provedor.

## Componentes e arquivos envolvidos

### Android

- `ui/CredenciamentoView.kt`, `ui/SituacaoCredenciamentoView.kt`, `ui/CartaoCreditoView.kt`, `ui/AutenticacaoModel.kt`, `ui/MainActivity.kt`.
- `auth/CredenciamentoApi.kt` ou novos `auth/CartoesApi.kt` e DTOs.
- `app/src/main/res/values/strings.xml` e drawable vetorial de calendário.
- `CredenciamentoFormularioTest.kt` e novos testes JVM de data, tokenizador HTTP e estado da carteira.

### Backend

- Novo controller protegido em `controller.app`, DTOs em `dto`, serviço/cliente em `service`, entidade e repositório em `entity`/`repository` de módulo próprio.
- `ConfiguracoesExternasService`/`AutenticacaoPagarme` para resolução do ambiente e credenciais atuais.
- Cliente REST Pagar.me V5, migration Liquibase para customer-user-env, testes REST/service/controller mockados.

## Impactos e riscos

- Chaves do ambiente DEV/PROD têm de estar configuradas; public key vai ao app e secret key nunca sai do backend.
- API móvel se estende ao backend e exige migration. Teste automático não chamará Stone/Pagar.me real.
- O token tem janela curta, é de uso único e não permite retry indiscriminado. Resultado incerto exige estratégia de consulta/reconciliação ou orientação para nova tentativa segura.
- Associação de customer não pode confiar em ID fornecido pelo app ou email não exclusivo.
- Campos PAN/CVV devem ser apagados em sucesso/erro e não devem entrar no estado `Estado` nem em persistência Android.
- Componente de data precisa manter acessibilidade e não bloquear edição textual ao adicionar drawable.
- “N cartões” significa adições repetidas sem limite arbitrário no Hub/app; respeitar limites/erros do provedor.

## Decisões propostas

- Provedor Stone/Pagar.me (confirmado pelo usuário).
- Tokenização direta no endpoint público Pagar.me; Hub recebe só token.
- Wallet para usuário Empresa; lista e adição múltipla. Cobranças e remoção/edição/escolha manual de principal ficam fora deste escopo.
- Status aprovado esconde apenas consulta e avanço indicados.
- Data continua com contrato ISO embora a entrada seja brasileira.

## Validação executada e pendente

1. Testado: conversão de data digitada em ISO, data inválida/futura e ISO para apresentação; testes JVM Android aprovados.
2. Build e suíte unitária Android aprovados com `./gradlew assembleDebug testDebugUnitTest`.
3. Build backend aprovado com `mvn -DskipTests package`; testes backend foram omitidos nesta execução.
4. Pendente: testes mockados dos endpoints/serviço Pagar.me, incluindo resposta incerta, autorização, isolamento multiusuário e erros. Não foi chamada conta externa.
5. Pendente: validação de migration contra PostgreSQL isolado; nenhum teste ou migração com gravação foi executado conforme restrição do usuário.
