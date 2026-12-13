# Tarefas — conta de recebimentos da plataforma

- [x] Registrar a regra global `DEV_MODE` em `.agents/AGENTS.md`.
- [x] Levantar o fluxo atual Pagar.me, contratos de credenciamento, configuração e telas administrativas.
- [x] Especificar contas separadas para DEV/PROD, proteção de dados e semântica da exclusão.
- [x] Implementar leitura explícita de credenciais Stone por ambiente, sem alternar `DEV_MODE`.
- [x] Persistir uma conta da plataforma por ambiente com dados criptografados.
- [x] Adicionar endpoints administrativos para consulta, cadastro/alteração bancária, atualização de status e exclusão lógica.
- [x] Sincronizar o `recipientMaster` do ambiente somente quando o recebedor estiver `ACTIVE`; limpar em status diferente e ao desvincular.
- [x] Adicionar migration e incluí-la no changelog master.
- [x] Exibir os controles DEV e PROD na seção Stone das Configurações do Sistema.
- [x] Explicar no painel que excluir desvincula localmente e não apaga o recebedor na Pagar.me.
- [x] Remover dados cadastrais/bancários dos logs de request ao Pagar.me.
- [x] Executar build Maven e build do painel sem executar testes.
- [x] Validar o changelog novo isoladamente e revisar a prévia SQL gerada em modo offline.
- [x] Validar o changelog master e revisar a prévia SQL contra o PostgreSQL local `hub_de_servicos/public`.
- [x] Aplicar as migrations pendentes autorizadas no PostgreSQL local `hub_de_servicos/public`.
- [x] Iniciar o backend local com Hibernate `ddl-auto: validate` e confirmar a inicialização após as migrations.

## Validação desta implementação

`mvn -DskipTests package` e `npm run build` passaram. O Liquibase validou o changelog master sem erros; a prévia SQL foi revisada antes de gravar. Foram aplicados os changesets pendentes `1-conta-recebimento-plataforma-stone` e `1-remover-fluxo-sms` no banco local `hub_de_servicos`, schema `public`. O segundo changeset removeu dados/configurações e artefatos antigos de SMS, em linha com a solicitação anterior do usuário para retirar esse fluxo. A consulta posterior confirmou a tabela de contas com linhas DEV e PROD, a ausência dos artefatos SMS removidos e os dois changesets registrados.

O backend iniciou com o perfil `local`, conectando ao mesmo banco/schema e mantendo `ddl-auto: validate`; Liquibase informou que o schema estava atualizado, Hibernate criou o `EntityManagerFactory` e Tomcat iniciou. A inicialização de verificação foi encerrada normalmente após a confirmação.

Não foram executados testes unitários ou de integração. O log anexado também contém o aviso `Standard Commons Logging discovery`; ele não causou a falha de inicialização. A causa fatal era `Schema-validation: missing table [stone_conta_recebimento_plataforma]`, resolvida pela migration aplicada. A criação real de recebedor e as ações no painel ainda precisam de validação com credenciais Stone DEV configuradas.
