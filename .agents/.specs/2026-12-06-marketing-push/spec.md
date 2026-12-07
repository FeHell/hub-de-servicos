# Marketing de notificações push

## Objetivo

Disponibilizar no painel administrativo uma área **Marketing** para compor, pesquisar, editar e disparar notificações push Android. O backend deve selecionar instalações registradas segundo o público **Todos**, **Empresas** ou **Trabalhadores**, enviar pelo Firebase Cloud Messaging e manter histórico auditável dos disparos.

## Regras

- O painel e as rotas de gerenciamento exigem a permissão administrativa da plataforma.
- Um administrador pode criar e editar uma mensagem (título, texto e público) e solicitar um ou mais disparos.
- Cada disparo mantém um retrato imutável do conteúdo e do público no momento do envio; editar a mensagem depois não altera o histórico.
- **Todos** seleciona instalações Android ativas de usuários ativos com vínculo ativo à aplicação Android.
- **Empresas** e **Trabalhadores** selecionam a mesma base e filtram pelas permissões de plataforma correspondentes. Usuários com ambos os papéis podem estar nos dois públicos.
- O backend registra ou atualiza tokens FCM enviados por uma sessão autenticada do app Android. O token não é retornado a clientes administrativos nem gravado em logs.
- O envio usa o projeto Firebase configurado para o ambiente ativo (`DEV_MODE`), exige a opção de envio habilitada e credenciais de servidor por Application Default Credentials (`GOOGLE_APPLICATION_CREDENTIALS` quando executado fora do Google Cloud).
- Disparos guardam estado, horário, totais de destinatários, aceitos e falhas. Tokens definitivamente inválidos são desativados.
- Não havendo instalações elegíveis, registrar `SEM_DESTINATARIOS` sem reportar sucesso de envio.
- A mensagem é armazenada separadamente do histórico de disparos, permitindo edição sem reescrever disparos anteriores.

## Contrato funcional

- `GET /api/v1/admin/marketing/mensagens`: pesquisa paginada por texto e público, incluindo resumo do último disparo.
- `POST /api/v1/admin/marketing/mensagens`: cria uma mensagem.
- `GET /api/v1/admin/marketing/mensagens/{id}` e `PUT /api/v1/admin/marketing/mensagens/{id}`: consulta e edita uma mensagem.
- `GET /api/v1/admin/marketing/mensagens/{id}/disparos`: consulta o histórico imutável dos disparos.
- `POST /api/v1/admin/marketing/mensagens/{id}/disparos`: registra e executa um disparo imediato.
- `PUT /api/v1/app/notificacoes/fcm`: registra ou atualiza o token FCM da instalação Android autenticada.
- `DELETE /api/v1/app/notificacoes/fcm`: desativa o token FCM da instalação Android autenticada ao sair da conta.

## Persistência

- `instalacao_push`: usuário, aplicação, token, plataforma, estado e horários de registro/uso; token único para evitar envio duplicado.
- `mensagem_marketing`: título, conteúdo, público, autor e timestamps de edição.
- `disparo_push`: mensagem de origem, cópia do conteúdo/público, estado, horários e contagens do FCM.
- A migration Liquibase é incluída no changelog master e mapeamentos JPA precisam validar contra `public`.

## Limites desta etapa

- O Android ainda não chamará as rotas de registro/desativação; a integração do cliente e a validação visual em dispositivo ficam para uma etapa Android. Até isso ocorrer, não haverá instalações FCM existentes para receber mensagens.
- O envio real exige credenciais de serviço Firebase do projeto correto, FCM habilitado para o ambiente e pelo menos uma instalação registrada. A resposta aceita pelo FCM não comprova exibição no aparelho.
- Não migrar nem alterar PostgreSQL sem confirmar o destino e obter autorização explícita para esta migration.
