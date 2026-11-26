# Especificação — barreira de validação de schema do backend

## Objetivo

Prevenir falhas no início do backend causadas por divergência entre entidades JPA e schema PostgreSQL após mudanças feitas pelo agente.

## Requisitos

- Mudanças em entidades ou mapeamentos persistentes exigem migration Liquibase correspondente e inclusão verificável no changelog master.
- A validação precisa distinguir compilação de validação real do schema: `mvn package` não prova que o banco possui as tabelas/colunas esperadas.
- Antes de gravar no PostgreSQL, confirmar banco, schema, perfil e autorização. Nunca testar migrações em destino desconhecido.
- Após aplicar migrations no destino autorizado, iniciar o backend com Hibernate `ddl-auto: validate` apontado para esse mesmo banco/schema.
- Se não houver autorização ou ambiente PostgreSQL seguro, não aplicar migration; declarar explicitamente que o backend não foi validado para reinício e indicar a migration pendente.
- Preservar `ddl-auto: validate` e o fluxo Liquibase documentado.

## Escopo

Adicionar a regra operacional e o critério de conclusão às instruções persistentes `.agents/AGENTS.md`.

## Fora de escopo

Alterar migrations de funcionalidades, configurar ambiente, introduzir dependências, iniciar container, executar gravações no PostgreSQL ou reestruturar CI.

## Critérios de aceitação

- O agente consulta a migration e seu include antes de dar por concluída mudança persistente.
- O agente não declara backend pronto para reiniciar quando só verificou build.
- Pendência de ambiente/autoridade é registrada sem executar gravações não aprovadas.
