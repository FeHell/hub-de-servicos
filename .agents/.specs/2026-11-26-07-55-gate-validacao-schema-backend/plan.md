# Plano — barreira de validação de schema do backend

## Estratégia técnica

Alterar somente as instruções persistentes `.agents/AGENTS.md`, criando uma seção de conclusão para mudanças em persistência. A seção definirá as verificações do mapeamento JPA, migration Liquibase, inclusão no changelog, destino PostgreSQL, aplicação no destino autorizado e inicialização com `ddl-auto: validate`.

O README do backend já descreve o fluxo local de aplicação Liquibase e Hibernate. O plano preserva esse procedimento e orienta o agente a referenciá-lo; não duplicará comandos que possam divergir do README.

## Impactos e riscos

- Torna explícito que build Maven não prova compatibilidade com o schema do banco.
- Mantém o banco configurado para `validate`, sem permitir criação/alteração automática pelo Hibernate.
- Pode deixar uma alteração sem declaração de pronta para reinício quando não houver ambiente autorizado. Isso evita ocultar uma validação pendente.
- Não há alteração funcional ou persistência decorrente da documentação.

## Validação

- Revisar o texto adicionado às instruções contra o procedimento do `hub-de-servicos-backend/README.md`.
- Confirmar que a regra impede execução de migração/testes com gravação sem destino autorizado.
- Nenhum build/teste de código é necessário para uma alteração exclusivamente documental.

## Arquivos afetados

- `.agents/AGENTS.md` (único arquivo de instrução a modificar após aprovação).
- Documentos desta solicitação em `.agents/.specs/2026-11-26-07-55-gate-validacao-schema-backend/`.
