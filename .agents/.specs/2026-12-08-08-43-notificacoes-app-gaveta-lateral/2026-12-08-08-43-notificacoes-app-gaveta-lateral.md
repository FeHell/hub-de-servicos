# Caixa de entrada de notificações no app Android

Solicitação: `2026-12-08-08-43-notificacoes-app-gaveta-lateral`
Criado em: 08/12/2026 08:43 — America/Sao_Paulo (UTC−03:00)
Estado: **aprovada pelo usuário em 08/12/2026 (“Aprovar e implementar”) — implementação concluída e conferida em emulador na mesma data (ver [tarefas](tasks.md))**. 

## Resumo

O app Android passa a buscar as notificações do usuário logado
(`GET /api/v1/app/notificacoes`, já existente no backend) e exibi-las numa
gaveta lateral direita, aberta pelo botão de sino no topo da tela — ao lado
da logo e do título "Conecta Cheff" do header `marca()`. Ao abrir a gaveta,
as notificações não lidas carregadas são marcadas como lidas
(`PUT /api/v1/app/notificacoes/{id}/leitura`, gravando `lida_em` no
backend).

- [Especificação e critérios de aceitação](spec.md)
- [Plano técnico](plan.md)
- [Tarefas e validações](tasks.md)

## Decisões propostas para aprovação

1. Ao **abrir** a gaveta, marcar como lidas todas as notificações não lidas
   da página carregada (primeiras 20), por chamadas sequenciais de leitura;
   a lista é exibida após essas tentativas.
2. Botão de sino somente nas telas autenticadas (Home e telas internas),
   sem contador/badge nesta etapa.
3. Primeira página apenas (sem “carregar mais” e sem gesto de swipe para
   fechar; fechar por toque fora da gaveta, botão fechar ou voltar).
4. Nenhuma alteração de backend ou de banco nesta etapa.

## Limites desta etapa

- Nenhum código, migration ou dado foi alterado na criação desta spec.
