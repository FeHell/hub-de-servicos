# Credencial de envio do Firebase no painel

## Objetivo

Permitir cadastrar a chave JSON da conta de serviço do Firebase em **Configurações → Sistema → Firebase Cloud Messaging (Android)** e usá-la para autenticar os envios do backend.

## Requisitos

- Persistir credenciais por ambiente em `configuracao_sistema`, no serviço `FIREBASE_ANDROID`.
- Marcar as duas credenciais como sensíveis e criptografá-las com o mecanismo AES-256-GCM já usado pelas chaves de API.
- Disponibilizar seleção de arquivo JSON para DEV e PROD sem preencher, exibir ou devolver o segredo em texto claro.
- Validar formato de conta de serviço e correspondência entre `project_id` da chave e o ID Firebase daquele ambiente.
- Usar a credencial armazenada ao inicializar Firebase Admin; manter ADC como fallback para ambientes gerenciados que não cadastrarem chave.
- Não registrar a chave, chave privada, e-mail de conta de serviço nem o conteúdo do JSON em logs ou auditoria.
- Incluir migration Liquibase idempotente para cadastrar as duas configurações vazias; salvar a chave fornecida separadamente, criptografada, após a migration.

## Critérios de aceite

- O formulário Firebase mostra credencial configurada/não configurada por ambiente e aceita selecionar arquivo JSON.
- Uma conta de serviço do projeto `hub-servicos-99932` pode ser salva em DEV; um arquivo inválido ou de outro projeto é rejeitado.
- `GET` administrativo indica se há credencial sem revelar seu conteúdo.
- O armazenamento no banco contém o valor no formato cifrado `v1:`; o push lê a credencial e inicializa o Firebase para o projeto correto.
- Os logs não revelam nenhum campo secreto.
- A migration é incluída no changelog master, validada e aplicada no PostgreSQL local autorizado (`hub_de_servicos`, schema `public`), e o backend valida o schema com `ddl-auto: validate`.
