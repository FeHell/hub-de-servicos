# Plano: pagamento de divulgação com cartão

1. Confirmar modelos atuais de preços, cartão, wallet e seleção de ambiente.
2. Criar contrato de pedido/status e armazenamento de pagamentos e snapshot de divulgação com idempotência.
3. Integrar o backend ao Pagar.me Orders usando `card_id`, carteira autenticada, credenciais e destinatário do `DEV_MODE`; criar controller e regras de segurança.
4. Atualizar o Android para enviar a compra, impedir chamadas repetidas, apresentar os estados do pagamento e remover os elementos PIX falsos.
5. Validar changelog e SQL preview para `hub_de_servicos/public`, aplicar a migration local autorizada e iniciar backend com Hibernate `validate`.
6. Executar builds de backend e Android. Não fazer cobrança real e não executar testes que gravem em PostgreSQL.

## Decisões técnicas

- Valor em centavos e total derivados no backend de `ParametrosAnuncioService`.
- Uma linha persistida por pedido de compra e uma chave única por usuário/aplicação para idempotência. O corpo de seleção fica em JSONB; o modelo inclui valores/ambiente/cartão/recebedor e retorno mínimo do provedor.
- A transação remota usa a mesma UUID como chave local e `Idempotency-Key` Pagar.me. Estados inconclusivos não são convertidos em recusa nem em sucesso.
- Consulta de status pertence ao usuário autenticado e nunca recebe `customer_id` ou `order_id` do cliente.
- Não usar PAN/CVV para o pagamento: a cobrança referencia o `card_id` PSP já cadastrado.
