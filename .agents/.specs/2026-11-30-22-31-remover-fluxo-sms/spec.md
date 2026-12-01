# Remover validação de telefone por SMS

## Objetivo

Remover o envio e a confirmação de códigos SMS do projeto: configuração administrativa, endpoints e serviços do backend, integração com Infobip e telas/estado do Android. Telefone continuará sendo um dado cadastral editável, validado apenas quanto ao formato e unicidade já exigidos pelo sistema.

## Requisitos

- Cadastro e edição de telefone devem salvar diretamente sem desafio, envio, reenvio ou validação de código SMS.
- O Android não deve apresentar tela de confirmação, estado de verificação, pendência de confirmação ou botão de envio SMS.
- A área administrativa não deve oferecer configuração do provedor SMS ou credenciais Infobip.
- O backend não deve expor rotas/DTOs de confirmação de telefone nem componentes de envio SMS.
- Remover metadados de verificação de telefone e dados de desafios da persistência por migration aditiva; preservar mudançasets Liquibase já existentes.
- Manter validação cadastral do formato do telefone, unicidade e pendência apenas quando o telefone estiver ausente.
- Não executar migration nem testes que gravem no PostgreSQL sem destino confirmado.

## Critérios de aceite

- Salvar perfil atualiza telefone diretamente sem chamada SMS.
- A resposta de perfil/admin não indica estado de verificação telefônica.
- Rotas e telas de SMS deixam de existir.
- Configuração Infobip/SMS removida da interface, API e catálogo de serviços.
- O app ainda permite informar e corrigir um telefone válido.
- A migration de limpeza é incluída no master, mas permanece não aplicada até validar o banco autorizado.
