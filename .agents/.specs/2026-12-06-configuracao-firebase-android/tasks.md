# Tarefas de configuração do Firebase

- [x] Conferir o pacote Android no arquivo de configuração fornecido.
- [x] Adicionar o JSON e configurar o plugin Google Services e o SDK do FCM.
- [x] Verificar o processamento do JSON e compilar a variante de debug com `./gradlew :app:assembleDebug`.
- [x] Expor o serviço `FIREBASE_ANDROID` no catálogo administrativo e validar projeto e ativação por ambiente.
- [x] Adicionar o formulário Firebase Android à tela de Configurações → Sistema.
- [x] Incluir a migration no changelog master, validar o arquivo novo e conferir sua prévia SQL offline.
- [x] Empacotar o backend e compilar o painel. Verificar o formulário, o contrato e as regras de configuração com testes sem PostgreSQL.
- [x] Validar o changelog master e a prévia SQL no PostgreSQL local `hub_de_servicos`, schema `public`.
- [x] Aplicar o changeset do Firebase e conferir seu registro no Liquibase e os quatro valores iniciais.
- [x] Iniciar o backend local com `ddl-auto: validate` após a aplicação pelo CLI.
- [x] Confirmar no navegador que o painel salva as configurações no PostgreSQL local.
- [x] Implementar configuração do servidor, serviço de envio Firebase, públicos de marketing e endpoints backend para instalações FCM.
- [x] Integrar o registro e a desativação de instalações no Android; solicitar permissão e receber notificações.
- [ ] Verificar o envio e o recebimento em uma instalação de teste.

O build de debug gerou o APK. Os recursos gerados pelo Google Services correspondem ao arquivo fornecido e o manifesto mesclado desativa a geração automática de tokens.

O Liquibase validou o changelog master e gerou a prévia no banco local. A prévia também incluía a remoção do SMS. Foi aplicado apenas `6-configuracao-firebase-android`, conforme a autorização. O histórico confirmou o changeset e a tabela `public.configuracao_sistema` confirmou o ID de DEV `hub-servicos-99932`, PROD sem ID e envio desativado nos dois ambientes.

O backend iniciou com o perfil `local` na porta temporária `18080` e o Hibernate validou o schema do mesmo banco. O Liquibase permaneceu desabilitado nessa execução de validação após a aplicação pelo CLI.

O app Android registra token após login/restauração, atualiza o token rotacionado, tenta desativá-lo antes do logout e exibe notificações com um canal próprio. `./gradlew :app:testDebugUnitTest :app:assembleDebug` passou. Os testes cobrem o contrato HTTP com Bearer/corpo e a sessão autenticada.

A validação de entrega real permanece pendente: não havia dispositivo conectado no ADB e a sessão não dispõe de credenciais ADC do Firebase. Configure credenciais do servidor fora do repositório e conecte/inicie uma instalação de teste antes de enviar uma mensagem real.

Em **Configurações → Sistema → Firebase Cloud Messaging (Android)**, o painel salvou um ID temporário em PROD e exibiu a confirmação. A consulta ao PostgreSQL confirmou a gravação. O campo foi limpo pelo próprio painel e uma nova consulta confirmou que os quatro valores iniciais foram restaurados.
