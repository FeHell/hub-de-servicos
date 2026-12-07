# Configuração inicial do Firebase no Android

O app `br.com.hubdeservicos.android` usa o projeto Firebase `hub-servicos-99932` por meio do `google-services.json` fornecido para o módulo `app`.

- O Gradle processa a configuração e inclui o SDK do Firebase Cloud Messaging (FCM).
- O FCM só gera tokens quando o fluxo de notificações habilitar o registro da instalação.
- O build de debug confirma a configuração. Recebimento e envio são validados nas etapas seguintes.

## Configuração administrativa

- Em **Configurações → Sistema**, exibir **Firebase Cloud Messaging (Android)** com ID do projeto e preferência de envio separados em DEV e PROD.
- Reutilizar as rotas administrativas de serviços externos, a autorização da plataforma, a auditoria e a tabela `configuracao_sistema`.
- Cadastrar `hub-servicos-99932` como projeto inicial de DEV. Iniciar PROD sem ID e os dois ambientes com envio desativado.
- Exigir um ID de projeto válido para salvar o envio como ativado no mesmo ambiente. Permitir salvar o ID e a ativação juntos. Permitir limpar o ID com envio desativado.
- As credenciais de envio serão provisionadas pelo ambiente do servidor quando o envio for implementado. Nesta etapa, a preferência de envio é persistida para uso futuro.
