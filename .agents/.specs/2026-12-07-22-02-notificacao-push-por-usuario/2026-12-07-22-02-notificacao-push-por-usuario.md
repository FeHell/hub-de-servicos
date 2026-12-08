# Notificação push persistida por usuário

Solicitação: `2026-12-07-22-02-notificacao-push-por-usuario`
Criado em: 07/12/2026 22:02 — America/Sao_Paulo (UTC−03:00)
Estado: **aprovada como está pelo usuário em 07/12/2026 — código implementado, changeset 8 aplicado somente no PostgreSQL local e inicialização validada em 08/12/2026; suíte PostgreSQL e disparo real pendentes (ver [tarefas](tasks.md))**. 

## Resumo

Hoje cada disparo de Marketing persiste apenas uma linha agregada em
`disparo_push` (retrato do conteúdo, status e totais) e nenhuma linha por
destinatário. Esta solicitação propõe que, a cada push enviado, o backend
persista:

- 1 notificação por usuário destinatário, consultável pelo app autenticado;
- 1 entrega por instalação/dispositivo destinatário, com o resultado do FCM.

- [Especificação e critérios de aceitação](spec.md)
- [Plano técnico](plan.md)
- [Tarefas e validações](tasks.md)

## Decisões propostas para aprovação

1. Criar notificação e entregas `PENDENTE` **antes** da chamada ao FCM; a
   notificação só aparece na caixa de entrada do app quando pelo menos uma
   entrega daquele usuário for `ACEITO`.
2. Manter o envio em lotes (`MulticastMessage`, até 500 tokens) com o payload
   atual (`idMensagem`/`idDisparo`); o `id` da notificação individual não vai
   no payload nesta etapa.
3. Sem tela nova no Android nesta etapa: push continua sendo exibido na
   bandeja do sistema e o histórico passa a existir na API do app.
4. Sem backfill: disparos anteriores a esta mudança não geram notificações,
   pois a lista de destinatários deles não foi preservada.

## Limites desta etapa

- Em 08/12/2026, somente o changeset `8-notificacao-push-por-usuario` foi
  aplicado, no PostgreSQL local confirmado pelo usuário; o changeset
  pré-existente `1-remover-fluxo-sms` permanece pendente.
