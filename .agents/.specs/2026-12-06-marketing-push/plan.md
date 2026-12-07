# Plano: marketing e notificações push

1. Adicionar ao backend o modelo de mensagens, instalações FCM e histórico imutável de disparos, com migration Liquibase.
2. Implementar registro de tokens autenticado para o app, consulta paginada, CRUD de mensagem e envio segmentado via Firebase Admin SDK.
3. Proteger rotas de marketing com permissão da plataforma e configurar Firebase Admin via Application Default Credentials e projeto/ativação já persistidos.
4. Adicionar menu e rotas Marketing no painel, serviço HTTP, pesquisa, formulário de edição e ações de disparo/histórico.
5. Atualizar README/tasks, executar build e testes que não gravem no PostgreSQL, validar o XML/changelog offline e revisar diff.
6. Deixar explícito o que depende de credenciais Firebase, registro no Android e aplicação autorizada da migration no banco local.
