# Diagnóstico e fluxo da carteira de cartões Pagar.me

Solicitação: `2026-11-26-08-29-cartoes-pagarme-listagem-exclusao`  
Criado em: 26/11/2026 08:29 — America/Sao_Paulo (UTC−03:00)  
Estado: **implementado e validado em builds/testes isolados**.

## Objetivo

Resolver a indisponibilidade exibida ao abrir Cartão de Crédito e alinhar o fluxo com as rotas Pagar.me V5 informadas: inclusão (`POST`), listagem (`GET`) e exclusão (`DELETE`).

## Diagnóstico verificado

A entrada na tela chama `GET /api/v1/app/cartoes/configuracao` e depois `GET /api/v1/app/cartoes`. O endpoint de configuração pode responder `503` quando a chave pública do ambiente é ausente/incompatível ou quando `lerStone()` não consegue obter as credenciais daquele ambiente. O endpoint de listagem também pode responder `503` quando a secret key não corresponde ao `DEV_MODE`. A interface apresenta apenas `estado.erro`, embora falhas da API possam ser registradas em `estado.erroPerfil`, ocultando o detalhe recebido.

Sem o corpo/status HTTP observado na chamada do usuário e sem consultar a configuração de sua instância, não é possível afirmar qual dessas condições está ocorrendo. A implementação deverá tornar a causa diagnóstica visível sem expor chaves.

## Escopo e regras

- Usar a chave pública do ambiente ativo para tokenizar no app e a secret key correspondente apenas no backend.
- Usar `POST /customers/{customer_id}/cards` com o token temporário, sem enviar PAN/CVV ao Hub.
- Listar a carteira usando `GET /customers/{customer_id}/cards`; interpretar a coleção retornada e refletir a fonte de verdade do provedor no cache seguro do Hub.
- Excluir usando `DELETE /customers/{customer_id}/cards/{card_id}`. A API Hub deve derivar usuário/customer da identidade autenticada, verificar a titularidade do cartão e remover o resumo local após confirmação do provedor.
- Incluir ação de exclusão na interface com confirmação explícita e atualizar a lista após sucesso.
- Continuar exigindo papel Empresa no app e backend. Não aceitar `customer_id` do cliente.
- Não persistir PAN, CVV, validade ou token temporário. Metadados de exibição permanecem limitados ao permitido pela implementação atual.
- Investigar e corrigir a causa de `503`; mostrar mensagens seguras úteis ao usuário/desenvolvedor, sem retornar ou registrar valores de credenciais.

## Arquivos e componentes previstos

- Android: `CartaoCreditoView.kt`, `AutenticacaoModel.kt`, `CartoesApi.kt`, `ApiAutenticacao.kt`, strings e testes unitários.
- Backend: `CartoesAppController.java`, `CartoesAppService.java`, DTOs, repositórios/entidades de cartões e cliente Pagar.me; a migration existente será preservada, salvo necessidade comprovada.
- Especificação atualizada nesta pasta. Não alterar outras mudanças locais.

## Critérios de aceitação

- A tela mostra a causa segura de indisponibilidade em vez de esconder `erroPerfil`.
- Uma conta Empresa válida consegue carregar cartões do endpoint Pagar.me e a interface reflete a resposta.
- A inclusão existente continua enviando somente token ao Hub e atualiza a carteira.
- A exclusão exige confirmação, só alcança um cartão pertencente à carteira autenticada e atualiza a tela depois da confirmação do provedor.
- Nenhuma secret key, PAN, CVV ou token temporário aparece em respostas ou logs.
- Os testes não chamam Pagar.me real. Não executar migrações ou testes que gravem no PostgreSQL sem confirmar o destino.

## Referências

O usuário forneceu exemplos de `POST`, `GET` e `DELETE` em `/core/v5/customers/{customer_id}/cards`. A referência oficial Pagar.me confirma inclusão na wallet, exclusão pelo customer/card, os metadados dos cartões e paginação por cursor ([Criar cartão](https://docs.pagar.me/reference/criar-cart%C3%A3o), [Excluir cartão](https://docs.pagar.me/reference/excluir-cart%C3%A3o), [Carteira de cartões](https://docs.pagar.me/docs/wallets), [Paginação](https://docs.pagar.me/reference/pagina%C3%A7%C3%A3o-1)).

Detalhes técnicos e validação estão em [spec.md](spec.md), [plan.md](plan.md) e [tasks.md](tasks.md).

Implementação final registrada em `tasks.md`. Os builds e testes confirmam compilação e comportamento isolado; inicialização com o banco/schema da aplicação não foi validada nesta tarefa.
