# Pagamento de divulgação por cartão

## Objetivo

Permitir que uma conta Empresa pague no Android a divulgação escolhida em `EncontrarTrabalhadorView`, usando um cartão salvo na carteira Pagar.me. O pagamento deve ser recebido somente pela conta da plataforma selecionada pelo `DEV_MODE`.

## Regras de negócio

1. O pagamento é exclusivo para usuários com papel `EMPRESA`.
2. A integração usa a chave e o recebedor da mesma configuração global: DEV quando `DEV_MODE=true`, PROD quando `DEV_MODE=false`. A operação não altera o modo global.
3. O único recebedor da transação é `stone.<ambiente>.recipientMaster`, previamente cadastrado e ativo para o ambiente selecionado. IDs Pagar.me Core v5 nos formatos `re_` e `rp_` são aceitos; o trabalhador não participa do pedido ou do split.
4. O cartão deve pertencer à carteira do usuário autenticado, à aplicação do token e ao mesmo ambiente selecionado no momento do pagamento. O cliente fornece apenas o `card_id`; nunca envia preço, customer ID, recebedor, chave, PAN ou CVV.
5. Antes do pedido, o backend garante que o customer Pagar.me tenha `document`, `document_type` e `type`. Se o customer ainda não tiver documento, o backend consulta o `holder_document` do cartão selecionado na carteira Pagar.me, classifica CPF/CNPJ, atualiza o customer e não persiste nem registra o documento localmente.
6. O backend recalcula o total com os parâmetros de divulgação persistidos. Valores enviados pelo Android não são aceitos como fonte de preço.
7. Um pedido confirmado pelo provedor é considerado pago somente quando o status do pedido for `paid`. Respostas pendentes continuam pendentes e podem ser consultadas pelo app.
8. Cada tentativa tem uma chave UUID de idempotência persistida localmente e enviada como `Idempotency-Key` ao Pagar.me. Reuso da chave com conteúdo diferente é rejeitado. A criação de pagamentos é serializada por usuário para impedir cobranças concorrentes em solicitações simultâneas. Nunca se repete uma cobrança com uma chave nova para recuperar uma resposta ambígua.
9. Persistir o resumo do anúncio, o valor calculado, os preços usados, o ambiente, o cartão mascarado, o destinatário, os identificadores/status do pedido e a situação local. Não armazenar PAN, CVV, documento do titular, segredo da API nem resposta bruta do provedor.
10. A tela permite escolher cartão de crédito ou PIX. Para cartão, o cliente seleciona um cartão salvo; para PIX, informa CPF/CNPJ e recebe QR Code/código copia e cola. Cada método usa seu endpoint próprio e mantém a mesma regra de recebedor da plataforma.
11. Recusa, indisponibilidade e resultado inconclusivo preservam o rascunho e permitem consultar/repetir com segurança. O app não apaga os dados escolhidos ao falhar.
12. Falhas do pagamento registram no backend o protocolo, o ambiente global, o recebedor da plataforma, a fase HTTP do Pagar.me, o status/código seguro, o diagnóstico sanitizado e a stack trace quando houver exceção técnica. Nunca registrar corpo bruto, PAN, CVV, e-mail, documento ou chaves. A tela deve mostrar um diagnóstico copiável com o protocolo para correlacionar com o console do backend.
13. O endereço de cobrança é parte do cadastro do usuário e fica persistido no perfil: CEP, logradouro, número, complemento opcional, bairro, cidade e UF. O CEP é preenchido com apoio do ViaCEP e pode ser corrigido manualmente.
14. A tela `EncontrarTrabalhadorView` não coleta endereço. Ela apresenta o endereço cadastrado e um botão para abrir `Meu Cadastro` se o dado estiver ausente ou incompleto. Ao salvar o endereço nesse caminho, o app retorna ao anúncio preservando as escolhas e habilita o pagamento.
15. O cliente não envia endereço no pedido de pagamento. O backend carrega o endereço do cadastro do usuário autenticado, valida a completude e usa os mesmos campos para associar `billing_address_id` ao cartão Pagar.me. Sem endereço completo, o pagamento é recusado antes da chamada ao provedor, com orientação para completar `Meu Cadastro`.

## Contrato esperado

- `POST /api/v1/app/anuncios/pagamentos`: recebe UUID de idempotência, categorias escolhidas, opções de push/banner, datas, período e `cardId`; retorna identificador local, status, total e dados seguros do cartão. O endereço vem do perfil persistido e não integra o corpo.
- `GET /api/v1/app/anuncios/pagamentos/{id}`: retorna o status seguro do pagamento pertencente ao usuário autenticado. Quando o provedor deixou o pedido pendente e há `order_id`, consulta o Pagar.me e atualiza a situação local.
- `GET/PUT /api/v1/app/perfil`: consulta e atualiza `enderecoCobranca` no cadastro. Endereço vazio pode ser removido; valores parciais são rejeitados; endereço completo é persistido na tabela `usuario`.
- O backend cria um pedido Pagar.me Core v5 com `customer_id` da carteira, `credit_card.card_id`, uma parcela, captura imediata e uma única regra de split de 100% para o recebedor da plataforma do ambiente ativo.
- Antes do pedido, o backend cria o endereço em `/customers/{customer_id}/addresses` quando o cartão ainda não possui o mesmo endereço e atualiza `/customers/{customer_id}/cards/{card_id}` com `billing_address_id`, `holder_name` retornado para o cartão e sua validade atual. O provedor exige `holder_name` no corpo desta atualização.
- O Android navega para uma tela de comemoração apenas quando a resposta da criação ou consulta do pagamento tem status `PAGO`, que corresponde ao pedido `paid` confirmado pelo backend. A tela apresenta ícones animados e informa que o marketing será feito em breve. Pagamentos pendentes, recusados ou indeterminados permanecem no fluxo de pagamento.

## Validação

- Validar payload, datas no futuro, ao menos uma modalidade de divulgação, valores de períodos e seleção do cartão.
- Validar preço e disponibilidade do recebedor antes de qualquer chamada de cobrança.
- Aceitar os prefixos de recebedor Core v5 (`re_` e `rp_`) confirmados pelo fluxo de credenciamento.
- Rejeitar cartão não vinculado à carteira autenticada/ambiente atual.
- Validar que o endereço persistido no perfil está completo e associá-lo ao cartão Pagar.me antes de enviar a cobrança.
- Tratar `paid`, `pending` e falha de modo distinto; erros e logs nunca expõem dados de cartão, segredo ou corpo bruto do Pagar.me.

## Fora desta etapa

- Parcelamento, estorno, gestão administrativa/histórico de pedidos e envio efetivo de push ou publicação do banner.
- Transferência ou split para contas de trabalhadores.

## Referências da integração

- [Criar pedido Pagar.me](https://docs.pagar.me/reference/criar-pedido-2)
- [Cartão de crédito Pagar.me](https://docs.pagar.me/reference/cart%C3%A3o-de-cr%C3%A9dito-1)
- [Objeto de cartões da carteira Pagar.me](https://docs.pagar.me/reference/cart%C3%B5es-1)
- [Criar customer Pagar.me](https://docs.pagar.me/reference/criar-cliente-1)
- [Pedido com split Pagar.me](https://docs.pagar.me/reference/criar-pedido-com-split-1)
- [Idempotência Pagar.me](https://docs.pagar.me/docs/o-que-%C3%A9)
- [Criar endereço Pagar.me](https://docs.pagar.me/reference/criar-endere%C3%A7o-1)
- [Editar cartão Pagar.me](https://docs.pagar.me/reference/editar-cart%C3%A3o)
