# Instruções do projeto

Este arquivo contém as instruções permanentes do repositório. Consulte-o antes de trabalhar neste projeto e siga também os README e as especificações da atividade quando forem aplicáveis.

## Regra permanente de ambiente global

`DEV_MODE` é a única seleção global de ambiente da plataforma. Quando está ativo, todos os recursos que dependem de integrações externas devem usar, juntos, os dados e as credenciais de DEV correspondentes; quando está inativo, devem usar, juntos, os dados e as credenciais de PROD. Isso se aplica a Stone/Pagar.me e Firebase, e a integrações futuras. Não criar seletores independentes por recurso nem trocar o modo global apenas para executar uma operação administrativa direcionada a outro ambiente. A configuração administrativa pode preparar ou consultar DEV e PROD explicitamente, sem alterar o `DEV_MODE` global.

## Configurações e ativação de funcionalidades

Nas próximas atividades, nunca criar dependência de `Run Configurations → Arguments` do Eclipse para configurar ou habilitar recursos. A aplicação deve funcionar sem exigir que o desenvolvedor adicione argumentos à execução.

Sempre que uma funcionalidade precisar de uma variável configurável, credencial, parâmetro ou controle de ativação, persistir o valor na tabela `configuracao_sistema` por meio do fluxo de configurações do backend. Incluir na mesma entrega a migration Liquibase necessária e, em **Configurações do sistema** do painel administrativo, o campo para informar ou editar o valor ou o controle para ativar e desativar a função. Aplicar a configuração salva sem depender de alterações na IDE.

Respeitar o `DEV_MODE` global para valores por ambiente. Restringir a edição aos administradores autorizados, auditar as mudanças e proteger valores sensíveis com a criptografia existente. Nunca gravar segredos nas migrations, nos logs ou na auditoria. Verificar a persistência, a leitura após salvar e o efeito da configuração na funcionalidade.

## Barreira obrigatória para mudanças de persistência no backend

Ao autorizar a implementação de uma atividade que exija migration, o usuário também autoriza a aplicação das migrations correspondentes no banco local de desenvolvimento `hub_de_servicos`, schema `public`. Essa autorização permanente vale apenas para esse banco local; nunca aplicar migrations em homologação ou produção sem autorização explícita para o ambiente nomeado. Antes de aplicar, confirmar que a conexão aponta para `hub_de_servicos/public`, revisar o changelog e sua prévia SQL e preservar `ddl-auto: validate`. Não pedir nova autorização para a migration local da atividade já autorizada; se as credenciais ou a conexão local não estiverem disponíveis, informar essa limitação e pedir somente o acesso necessário.

Uma alteração de código que compila não está pronta para reiniciar o backend até que sua compatibilidade com o schema tenha sido verificada. O Hibernate usa `ddl-auto: validate`; portanto, toda entidade e todo mapeamento persistente novo ou alterado precisam corresponder ao schema criado pelas migrations Liquibase.

Antes de encerrar uma tarefa que altere entidades JPA ou schema:

1. Conferir o mapeamento explícito de tabelas, colunas e constraints afetadas.
2. Criar ou atualizar uma migration Liquibase correspondente, preservar changesets já aplicados e confirmar que a migration está incluída no changelog master.
3. Conferir banco, schema e histórico do Liquibase no destino que será usado. O banco da aplicação deve ser `hub_de_servicos`, no schema `public`, conforme o guia do [backend](../hub-de-servicos-backend/README.md#desenvolvimento-local).
4. Validar o changelog e revisar a prévia SQL (`liquibase validate` e `liquibase update-sql`) antes de aplicar qualquer migration.
5. Aplicar a migration somente após confirmar que o destino é o ambiente autorizado para gravação. Depois, iniciar o backend com as mesmas credenciais, perfil, banco e schema, mantendo `ddl-auto: validate`.
6. Se o fluxo local aplicar a migration na inicialização, manter Liquibase habilitado. Se a migration foi aplicada pelo CLI, seguir o README para validar o Hibernate com Liquibase desabilitado somente nessa inicialização posterior.

Executar migrations locais quando cobertas pela autorização permanente acima, após verificar o destino e a prévia. Não executar migrations, testes de integração ou qualquer teste que grave em outros bancos PostgreSQL sem confirmação do destino e autorização aplicável. Não usar `ddl-auto: create`, `update` ou `create-drop` para contornar divergências.

Se não houver destino PostgreSQL autorizado ou disponível, não aplicar a migration nem afirmar que o backend está pronto para reiniciar. Registrar explicitamente que a validação do schema/inicialização está pendente, identificar a migration necessária e indicar que ela precisa ser aplicada ao banco/schema usados pelo backend. `mvn package` e testes sem PostgreSQL confirmam compilação/comportamentos isolados, mas não confirmam a presença das tabelas no banco.

Ao finalizar, distinguir no retorno: build, validação do changelog, migration aplicada e inicialização validada. Marcar cada etapa como concluída somente quando executada e verificada. Uma falha `Schema-validation: missing table/column` significa divergência entre o mapeamento JPA e o schema conectado; verificar primeiro o destino e o histórico Liquibase, sem desabilitar a validação Hibernate como correção.

## Skills do projeto

Para atividades de interface, leia e aplique a skill específica em `.agents/skills/` antes de editar: `hub-vue-frontend` para `hub-de-servicos-front`, `hub-android-native-ui` para o app Android e `hub-ios-swiftui` somente quando houver um projeto iOS. Para mudanças que cruzem plataformas, aplique também `hub-accessibility-and-ui-quality` e `hub-api-client-integration` conforme o escopo. As skills complementam estas instruções e não podem substituí-las nem contrariar a spec aprovada.
