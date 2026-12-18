# Pagamento de divulgação por PIX

## Objetivo

Permitir que uma conta Empresa escolha cartão ou PIX para pagar a divulgação no Android. O CPF/CNPJ do pagador é editado e salvo em Meu Cadastro; o app e o backend usam esse perfil como fonte para gerar o PIX, sem enviar o documento no pedido de pagamento. O app mostra QR Code/código copia e cola e consulta o status. O backend encaminha a cobrança à Pagar.me, recebe confirmações por webhook e direciona 100% do pagamento à conta da plataforma selecionada pelo `DEV_MODE`.

## Regras de negócio

1. A cobrança é exclusiva para usuários com papel `EMPRESA`.
2. A integração usa a chave secreta, a conta e o recebedor do ambiente selecionado por `DEV_MODE`, exatamente como o pagamento por cartão. A operação não altera o modo global.
3. O único recebedor da transação é `stone.<ambiente>.recipientMaster`. O PIX usa a mesma regra de split de 100% do cartão para a conta de recebimento da plataforma. Na data desta atividade, apenas a conta `DEV` está cadastrada e `ACTIVE`, e o `recipientMaster` de DEV coincide com ela.
4. O backend recalcula o total com os parâmetros de divulgação persistidos. Valores enviados pelo cliente não são aceitos como fonte de preço.
5. O pedido PIX envia o `Idempotency-Key` igual à UUID de idempotência local. Reuso da chave com conteúdo diferente é rejeitado. Não se repete uma cobrança com uma chave nova para recuperar uma resposta ambígua.
6. O CPF/CNPJ é opcional no cadastro, mas, quando informado, deve ser um documento numérico válido e é persistido em `usuario.documento_pagador` como dígitos. O app aplica máscara dinâmica CPF/CNPJ em Meu Cadastro e envia somente os dígitos. Ao gerar PIX, o backend lê o documento desse perfil, valida quantidade e dígitos verificadores e encaminha documento, nome, e-mail, telefone e endereço de cobrança salvos à Pagar.me. O pedido PIX não recebe documento; a cobrança não persiste o documento e logs não podem registrá-lo.
7. A cobrança PIX é criada aberta para consulta, com expiração de uma hora. O backend persiste o QR Code, o código copia e cola, a URL do QR, os identificadores de pedido/cobrança/transação e os status do provedor. O app exibe QR/código e permite copiar o código.
8. O status local é `PROCESSANDO` enquanto a criação está em andamento, `PENDENTE` quando o QR está disponível, `PAGO` quando o pedido/cobrança/transação estiver pago e `RECUSADO`, `EXPIRADO`, `ESTORNADO`, `ERRO`, `CANCELADO` ou `INDETERMINADO` nos demais casos.
9. O webhook é público, mas não confia no corpo recebido: ele extrai o identificador do pedido/cobrança, localiza a cobrança local e sempre relê o pedido no Pagar.me com a chave secreta antes de alterar o status. Eventos repetidos são idempotentes por status e pelo identificador do último evento.
10. A consulta pertence ao usuário autenticado e à aplicação do token. Se a cobrança ainda estiver aberta e houver `order_id`, o backend relê o Pagar.me para se recuperar de webhook perdido. O app oferece consulta do status e só navega à tela de comemoração quando recebe `PAGO`. Cobranças vencidas sem confirmação passam a `EXPIRADO`.
11. Não armazenar PAN, CVV, segredo da API nem corpo bruto do provedor. O documento do pagador é armazenado somente no cadastro do usuário, de acordo com esta regra, e não na cobrança. Logs podem conter o identificador local, o ambiente, o recebedor, o status e os IDs públicos do Pagar.me, nunca dados pessoais.
12. Recusa, indisponibilidade ou resultado inconclusivo preservam a cobrança local para consulta e não geram uma segunda cobrança automática.
13. A empresa pode alternar livremente antes de concluir. Selecionar PIX de novo gera outra cobrança com nova chave. O backend tenta cancelar o PIX anterior em segundo plano ao iniciar outro pagamento. Uma falha de cancelamento permite que o PIX antigo expire pela Pagar.me e não bloqueia o próximo pagamento.
14. Quando push ou banner for selecionado e não houver horário escolhido, a primeira sugestão é o horário atual acrescido de dez minutos, arredondado para a precisão de minuto exibida no formulário.
15. Ao selecionar PIX (ou tocar em gerar de novo), enquanto a cobrança está sendo gerada e ainda não há resultado, o app exibe indicativo visual explícito de andamento — progresso indeterminado acompanhado do texto "Gerando PIX…" na seção do QR Code e o mesmo rótulo no botão principal desabilitado — em vez de deixar a área vazia até a resposta chegar. O anúncio é feito também por acessibilidade (`announceForAccessibility`). A confirmação do pagamento continua dependendo exclusivamente da resposta do backend.

## Contrato esperado

- `PUT /api/v1/app/perfil`: aceita `documentoPagador` opcional (vazio limpa, preenchido deve ser CPF/CNPJ válido) e retorna o campo salvo como dígitos.
- `POST /api/v1/app/anuncios/pagamentos/pix`: recebe UUID de idempotência, categorias escolhidas e opções/datas de push e banner, sem documento do pagador. O backend carrega o CPF/CNPJ do perfil autenticado. Retorna `id`, `status`, `totalCentavos`, `moeda`, `qrCode`, `qrCodeUrl`, `expiraEm`, `mensagem` e `atualizadoEm`.
- `GET /api/v1/app/anuncios/pagamentos/pix/{id}`: retorna o mesmo contrato para polling do app, restrito ao usuário e à aplicação autenticados.
- `POST /api/v1/app/anuncios/pagamentos/pix/{id}/cancelar` solicita o cancelamento da cobrança PIX do próprio usuário e da aplicação e confirma o estado pelo recurso da cobrança na Pagar.me. A troca de método independe desse retorno.
- `POST /api/v1/webhooks/pagar-me/pix`: recebe o evento do Pagar.me sem sessão do app. O retorno é vazio; falhas transitórias do provedor retornam erro para permitir a retentativa do webhook.

## Validação

- Validar payload, datas no futuro, ao menos uma modalidade de divulgação, valores de períodos e documento válido no perfil para o PIX.
- Validar disponibilidade do recebedor antes de qualquer chamada de cobrança.
- Rejeitar identificadores Pagar.me fora dos formatos Core v5.
- Tratar `paid`, `pending`, falha e expiração de modo distinto.
- Garantir que erros e logs não exponham segredo, documento, e-mail ou corpo bruto do Pagar.me.
- Permitir selecionar PIX sem cartão salvo e cartão sem CPF/CNPJ; selecionar PIX exige CPF/CNPJ válido já salvo em Meu Cadastro e não exibe campo de documento no formulário de pagamento.
- Verificar os endpoints Android de criação e consulta PIX, apresentação do QR/código de pagamento e navegação após confirmação `PAGO`.

## Fora desta etapa

- Cancelamento administrativo, histórico de cobranças e conciliação financeira. (O estorno administrativo de pagamento `PAGO` foi implementado na spec de contratações/oportunidades.)
- Envio efetivo de push ou publicação do banner após a aprovação.

## Estado da implementação

- Backend: endpoints autenticados para criar e consultar cobranças, persistência/idempotência, leitura do status no Pagar.me, webhook com confirmação consultada no provedor e split de 100% para o recebedor da plataforma.
- No Android, cada seleção válida de PIX gera um novo QR e código copia e cola. A consulta mantém a cobrança e a tela de sucesso depende da confirmação de pagamento.
- O backend exige nome, e-mail, telefone, CPF/CNPJ e endereço de cobrança válidos no perfil da empresa para montar o customer Pagar.me. Nenhum pagamento real foi confirmado como parte da validação de build/testes.
