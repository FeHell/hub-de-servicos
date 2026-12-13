# Tarefas — conta de recebimentos da plataforma

- [x] Registrar a regra global `DEV_MODE` em `.agents/AGENTS.md`.
- [x] Levantar o fluxo atual Pagar.me, contratos de credenciamento, configuração e telas administrativas.
- [x] Especificar contas separadas para DEV/PROD, proteção de dados e semântica da exclusão.
- [ ] Implementar leitura explícita de credenciais Stone por ambiente.
- [ ] Persistir uma conta da plataforma por ambiente com dados criptografados.
- [ ] Adicionar endpoints administrativos para consulta, cadastro/alteração, atualização de status e exclusão lógica.
- [ ] Sincronizar o `recipientMaster` do ambiente somente após confirmação do provedor.
- [ ] Adicionar migration e incluí-la no changelog master.
- [ ] Exibir os controles DEV e PROD na seção Stone das Configurações do Sistema.
- [ ] Explicar no painel que excluir desvincula localmente e não apaga o recebedor na Pagar.me.
- [ ] Remover dados cadastrais/bancários dos logs de request ao Pagar.me.
- [ ] Executar build Maven e build do painel.
- [ ] Executar `liquibase validate` e revisar a prévia SQL.
- [ ] Aplicar migration no PostgreSQL `hub_de_servicos/public` e iniciar backend somente quando a autorização para esta migration estiver confirmada.
