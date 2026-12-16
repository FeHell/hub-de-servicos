# Plano: pagamento de divulgação por PIX

1. Confirmar o ambiente global, a conta receptora única e o `recipientMaster` no PostgreSQL local.
2. Criar DTOs validados de criação e resposta da cobrança PIX.
3. Criar entidade, repositório e migration para a cobrança PIX, com QR, expiração, identificadores Pagar.me e idempotência.
4. Incluir a migration no changelog master e aplicar no banco local autorizado.
5. Implementar a persistência transacional com bloqueio por usuário, idempotência e expiração de cobranças antigas.
6. Implementar o cliente Pagar.me Orders para PIX, reutilizando autenticação, tratamento seguro de erro e o split para o recebedor da plataforma.
7. Implementar o serviço de criação, consulta e processamento de webhook.
8. Criar endpoints autenticados de pagamento/consulta e webhook público, com liberação no `SegurancaWeb`.
9. Adicionar testes unitários do cliente Pagar.me e teste de integração do fluxo quando o PostgreSQL de teste estiver disponível.
10. Atualizar o README e validar build, changelog, migration e inicialização com Hibernate `validate`.

## Decisões técnicas

- Tabela separada `pagamento_anuncio_pix`: o fluxo de cartão existente tem campos obrigatórios e semântica de resposta diferentes; separar evita alterar o contrato já publicado.
- O QR Code e o código copia e cola são persistidos para o app consultar sem chamar o provedor a cada polling.
- O webhook nunca aplica o corpo recebido diretamente; ele relê o pedido no Pagar.me antes de atualizar o status local.
- O cliente envia `customer` inline com nome, e-mail, documento e telefone do perfil, sem depender de carteira de cartão.
- O PIX usa o mesmo split de 100% do cartão para `recipientMaster`; a limitação do simulador PIX com split fica registrada para a validação externa.
