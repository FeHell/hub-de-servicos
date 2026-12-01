# Especificação — diagnóstico e fluxo da carteira Pagar.me

## Objetivo

Corrigir a abertura indisponível da tela Cartão de Crédito e completar os fluxos de inclusão, listagem e exclusão pela carteira Pagar.me V5.

## Requisitos funcionais

- A seção deve carregar configuração, customer/carteira e os cartões da conta Empresa autenticada.
- A listagem deve consultar `GET /customers/{customer_id}/cards` no Pagar.me, percorrendo `paging.forward_cursor` quando presente, não apenas o cache local.
- A inclusão continua usando tokenização direta no app e `POST /customers/{customer_id}/cards` no backend.
- O usuário pode excluir um cartão da lista, mediante confirmação, usando `DELETE /customers/{customer_id}/cards/{card_id}`.
- A lista é atualizada após exclusão confirmada e após adição.
- A listagem deve incluir mais de uma página quando o provedor retornar cursor.
- Erros de configuração retornados pelo backend devem ser exibidos no contexto da tela, sem mascarar como erro genérico quando houver mensagem segura.
- As rotas de cartões devem passar pela cadeia de segurança para usuários autenticados do app; a autorização de papel Empresa continua validada no serviço.
- O envio deve chegar ao controller `POST /api/v1/app/cartoes`; os dados digitados permanecem na tela durante o processamento e em caso de erro.
- O formulário só limpa os campos depois da confirmação de sucesso do backend.
- O campo Código de segurança mostra os dígitos enquanto são digitados; não deve usar variação de entrada de senha.
- Com um ou mais cartões salvos e a lista carregada, o formulário fica recolhido e a tela oferece “Adicionar outro cartão”. O formulário abre automaticamente quando a carteira não contém cartões e após a ação explícita do usuário.
- Enquanto a lista inicial carrega, o formulário permanece recolhido até confirmar se há cartões; erro de carregamento deve continuar exibido e permitir recuperação.

## Regras de autorização e segurança

- Validar Empresa e identidade da aplicação em todas as operações.
- Resolver customer/card no backend pela carteira do usuário autenticado. Nunca confiar em customer ID ou vínculo de cartão fornecido pelo app.
- Usar secret key somente no backend e chave pública apenas para tokenização.
- Nunca transmitir PAN/CVV/validade ao Hub nem persistir token efêmero.
- Atualizar o cache local só a partir de resposta confirmada do provedor; remover localmente somente após exclusão confirmada ou reconciliação segura.
- Sanitizar logs e mensagens; não registrar headers Authorization, chaves, tokens ou corpos sensíveis.

## Escopo

Android, API autenticada do app, serviço de cartões e integração Pagar.me, sincronização do cache atual e testes sem acesso real ao provedor.

## Fora de escopo

Cobrança, edição de cartão, seleção manual de principal, migração de clientes já existentes de outro sistema, mudanças de schema sem necessidade demonstrada, chamadas reais ao Pagar.me e operações PostgreSQL sem autorização do destino.

## Critérios de aceitação

- A causa segura de `503` fica observável e a configuração correta do ambiente permite entrar na seção.
- A tela mostra os cartões que o endpoint de listagem retorna.
- Exclusão só ocorre após confirmação e após autorização do proprietário.
- Falha do provedor preserva a lista/cache confirmado anterior e informa erro recuperável.
- PAN/CVV/token não ficam em estado persistente, banco ou logs.
