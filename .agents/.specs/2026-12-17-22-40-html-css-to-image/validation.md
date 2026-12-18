# Validação em 17/12/2026

## Persistência e inicialização

- O destino local foi confirmado em modo somente leitura como `127.0.0.1:5432/hub_de_servicos`, schema `public`, com 52 registros anteriores no histórico e nenhuma entrada de HCTI.
- Liquibase 4.31.1 executou `validate` e `update-sql`. A prévia mostrou só o changeset `20261217-html-css-to-image`. O `update` aplicou esse changeset. O histórico mostrou `EXECUTED`, com oito configurações, duas chaves sensíveis vazias e os dois ambientes desativados. Não houve mudança de mapeamento JPA.
- O JAR iniciou em perfil local no mesmo destino com conexão de leitura e Hibernate em `ddl-auto: validate`. Liquibase ficou desabilitado apenas nessa validação após a aplicação pelo CLI. O teste adiou o primeiro ciclo do monitor e encerrou o servidor depois de confirmar HTTP 401 na nova rota sem autenticação.

## Testes e builds

- Passaram os 16 casos de `ClienteUsoHctiTest` com HTTP simulado e os 11 de `ConfiguracoesHctiTest` com repositório simulado e criptografia real. Incluem Basic Auth, isolamento entre ambientes, chave em branco, rotação, seleção de ciclo UTC, consumo zero, cota ausente, excesso, timeout, redirecionamento e erros do provedor.
- Passaram todos os 14 testes de `SistemaPagina.test.ts`, incluindo quatro novos do HCTI. Chrome via Playwright com API simulada, em 1.400 e 375 px, verificou ativação, erros associados, Tab, envio com Enter, limpeza da chave após salvar, falha de permissão, nova consulta e exibição de 12 consumidos e 38 disponíveis para cota de 50. Sem rolagem horizontal. Não houve gravação de credenciais de teste no banco.
- O frontend passou no typecheck e no build. ESLint e Prettier passaram nos cinco arquivos Vue e TypeScript alterados para esta entrega.
- A suíte geral Java sem PostgreSQL teve 141 testes e reproduziu 13 problemas conhecidos em `ContratosCompatibilidadeTest` e `ClienteRecebedorPagarmeTest`. O pacote foi gerado com sucesso com 124 testes ao excluir essas duas classes e as integrações PostgreSQL.
- A suíte geral Vue teve 69 de 72 testes aprovados. As três falhas em `UsuarioFormulario.test.ts` se repetiram na execução isolada. O lint global apontou uma variável sem uso em `EnderecoCredenciamentoFormulario.vue` e cinco avisos em `CampoTexto.vue`. O Prettier global apontou `ParametrosAnuncioFormulario.vue`. Há [registro anterior desses problemas](../2026-12-15-contratacoes-servicos-oportunidade-trabalho/validation.md).

## Validação externa pendente

Para validar com o fornecedor, cadastrar no painel o API ID e a API Key de DEV com permissão `usage:read`, preencher a cota do plano se conhecida, ativar e salvar. Reabrir o painel, conferir a indicação de chave cadastrada e usar **Testar conexão e consultar créditos**. Comparar ciclo e consumo com o painel da organização. A chave mestra existente do Hub deve estar disponível para criptografar credenciais. Não houve chamada real ao HCTI ou geração de imagem.
