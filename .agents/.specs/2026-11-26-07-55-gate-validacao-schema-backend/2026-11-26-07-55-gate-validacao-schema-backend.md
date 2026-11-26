# Barreira de validação de schema antes de encerrar mudanças no backend

Solicitação: `2026-11-26-07-55-gate-validacao-schema-backend`  
Criado em: 26/11/2026 07:55 — America/Sao_Paulo (UTC−03:00)  
Estado: **planejamento aguardando aprovação**.

## Objetivo

Evitar que mudanças de persistência sejam apresentadas como prontas para reiniciar o backend sem confirmar que a migration correspondente está no changelog e aplicada ao banco/schema usado pelo processo. O erro reportado aconteceu porque Hibernate `validate` encontrou a entidade `CartaoPagarmeEntity` sem encontrar `public.cartao_pagarme` no banco.

## Solução proposta

Acrescentar uma barreira obrigatória nas instruções persistentes em `.agents/AGENTS.md`. Para toda mudança que afete entidades, tabelas, colunas, constraints ou relacionamentos, o agente deverá conferir o mapeamento e a migration, validar que o changeset está incluído no master changelog, conferir o destino e o histórico do Liquibase, e executar a inicialização com Hibernate `ddl-auto: validate` somente depois da migration estar aplicada ao mesmo banco/schema.

Se o destino de PostgreSQL não estiver autorizado ou disponível, o agente não executará migration nem teste que grave dados. Deverá finalizar informando claramente que o backend ainda não foi validado para reinício e que a migration precisa ser aplicada antes da inicialização. Build do código, isoladamente, não será tratado como validação de compatibilidade do schema.

## Arquivos afetados

- Modificar `.agents/AGENTS.md` para registrar a barreira e a regra de comunicação de pendências.
- Não modificar código, entities, migrations ou configuração do backend nesta solicitação.
- Não aplicar mudanças ao banco nem executar testes que gravem no PostgreSQL.

## Critérios de aceitação

- As instruções exigem conferir o par entidade/migration e o include do Liquibase em qualquer mudança persistente.
- O procedimento distingue build, validação do changelog, aplicação de migration e inicialização com `ddl-auto: validate`.
- Sem destino autorizado para gravação, o retorno declara o backend pendente para reinício e não sugere que o build garante inicialização.
- A documentação existente e as restrições do usuário sobre PostgreSQL são preservadas.

## Documentos complementares

- [Especificação](spec.md)
- [Plano](plan.md)
- [Tarefas](tasks.md)

**Aguardando aprovação explícita deste planejamento antes de modificar as instruções do projeto.**
