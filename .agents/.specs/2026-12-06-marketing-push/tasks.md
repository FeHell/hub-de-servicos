# Tarefas: marketing e notificações push

- [x] Confirmar contratos e regras de segmentação com os modelos de usuário e app existentes.
- [x] Criar entidades, repositórios, migration Liquibase e incluir migration no changelog master.
- [x] Adicionar Firebase Admin SDK com credenciais ADC fora do repositório.
- [x] Implementar registro e desativação autenticados dos tokens FCM Android.
- [x] Implementar API administrativa para pesquisar, criar, editar mensagens e consultar histórico de disparos.
- [x] Implementar públicos Todos/Empresas/Trabalhadores, envio em lotes FCM e tratamento de tokens inválidos.
- [x] Implementar menu Marketing, pesquisa, edição e disparo no painel administrativo.
- [x] Integrar o app Android: obter e registrar token após login/restauração, tratar rotação de token, desativar antes do logout e exibir notificações recebidas.
- [x] Solicitar permissão de notificações no Android 13 ou posterior e criar o canal de notificações.
- [x] Atualizar README do backend e Android.
- [x] Cobrir segmentação e configuração Firebase indisponível com testes unitários sem PostgreSQL.
- [x] Cobrir chamadas HTTP Android para registrar/desativar token e o uso da sessão autenticada.
- [x] Executar build e testes JVM Android: `./gradlew :app:testDebugUnitTest :app:assembleDebug`.
- [x] Executar build do frontend e testes de navegação Marketing; 38 testes em 8 arquivos passam fora da suíte de usuários.
- [x] Executar pacote/teste unitário do backend sem gravação no PostgreSQL.
- [x] Executar `liquibase validate` no changelog principal e no changeset isolado; revisar `update-sql` contra o banco/schema confirmados.
- [x] Aplicar somente `7-marketing-campanhas-push` ao banco local `hub_de_servicos`, schema `public`.
- [x] Iniciar backend atualizado no perfil local com Liquibase desabilitado para essa execução pós-CLI e confirmar `ddl-auto: validate` e inicialização.
- [ ] Validar registro e remoção do token no app em uma instalação Android conectada.
- [ ] Fazer um disparo FCM real e confirmar entrega em instalação de teste.

## Resultado de validação

O PostgreSQL local confirmou o destino `hub_de_servicos/public`; as três tabelas de Marketing foram criadas e o changeset aparece no histórico Liquibase. O backend iniciou com o mapeamento Hibernate validado. A prévia do changelog principal também mostrou `db/migration/remover-sms.xml` como pendente. Ela não foi aplicada nesta atividade; a inicialização de validação usou `spring.liquibase.enabled=false` para manter a alteração restrita ao Marketing.

O build e os testes JVM Android passaram. As chamadas de registro/desativação foram verificadas com HTTP simulado, incluindo rota, Bearer e corpo com o token. O build frontend passou; 38 testes em 8 arquivos e os dois testes de navegação do menu Marketing passaram. A suíte completa do Vitest ainda registra três falhas preexistentes em `UsuarioFormulario.test.ts`: procuram `#usuario-form-login`, campo comentado no componente que já estava modificado antes desta atividade.

O teste manual no dispositivo e o envio real não puderam ser executados: `adb devices` não encontrou aparelho conectado, e não há Application Default Credentials (`gcloud ADC` ou `GOOGLE_APPLICATION_CREDENTIALS`) disponíveis nesta sessão. Configure as credenciais de servidor fora do repositório e conecte/inicie uma instalação de teste para concluir essas duas validações.
