# Plano: contratações de serviços e oportunidade de trabalho

## Alternância entre PIX e cartão

1. Separar a seleção de PIX da consulta no Android, descartando o estado da tentativa anterior e ignorando sua imagem atrasada.
2. Na criação, distinguir repetição pela mesma chave de uma nova intenção. Identificar o PIX anterior sob bloqueio do usuário e solicitar o cancelamento pelo ID depois de registrar a nova tentativa.
3. Verificar a alternância, a renovação do QR e a idempotência sem cobrar usuários.

## Implementação inicial

1. Confirmar no código atual do cartão e do PIX os pontos de validação, hash, snapshot e mudança para `PAGO` que serão compartilhados com jornadas e persistência.
2. Criar DTOs de jornada e reutilizar um único validador de jornada no backend (`America/Sao_Paulo`, relógio injetado), aplicado aos pedidos de cartão e PIX.
3. Incluir `jornadas` no hash canônico e no snapshot `dados_anuncio` dos dois fluxos de pagamento, rejeitando idempotência com conteúdo diferente.
4. Criar enums, entidades, repositórios e migration Liquibase para `oportunidade_trabalho`, `oportunidade_vaga`, `oportunidade_jornada` e `servico_contratado`, com FKs, checks, unicidades e índices definidos na spec.
5. Incluir a migration no changelog master, validar changelog e prévia SQL, aplicar somente em `hub_de_servicos/public` e conferir mapeamento com `ddl-auto=validate`.
6. Implementar o serviço de contratação, chamado dentro da mesma transação que atualiza o pagamento para `PAGO`:
   - bloqueio por usuário e verificação de contratação já existente pelo pagamento;
   - leitura do snapshot `dados_anuncio`;
   - cópia de vagas e localização do perfil;
   - gravação de oportunidade, vagas, jornadas e serviços;
   - push por data e banner por período com valores e agendamentos do snapshot;
   - situação inicial `PAGO`/`PENDENTE`.
7. Integrar o serviço de contratação aos dois pontos de confirmação:
   - cartão: atualização transacional para `PAGO` em `PagamentoAnuncioPersistencia.atualizar`;
   - PIX: atualização transacional para `PAGO` em `PagamentoAnuncioPixPersistencia.atualizarSituacao`, cobrindo consulta e webhook.
8. Garantir que falha na contratação desfaça a confirmação local e que nova consulta/webhook repita a operação sem duplicar registros; registrar logs sem dados sensíveis.
9. Criar controller e DTOs de leitura `GET /api/v1/app/oportunidades` e `GET /api/v1/app/oportunidades/{id}`, restritos a `EMPRESA`, ao usuário e à aplicação do token; liberar as rotas no `SegurancaWeb`.
10. Backend administrativo:
    - criar `AdministracaoOportunidadeController` em `/api/v1/admin/marketing/oportunidades` e serviço com `@PreAuthorize("@acessoAdministrativo.plataforma(authentication)")`;
    - implementar pesquisa paginada com `PaginaBean.requisicao`, ordenação `criadoEm DESC` e filtros por empresa, vaga, tipo de serviço, situação de execução, modalidade da jornada e período de criação em `America/Sao_Paulo`;
    - implementar consultas em lote para vagas, jornadas e resumo dos serviços da página, evitando N+1;
    - montar o detalhe completo com empresa, aplicação, vagas, localização, jornadas, serviços e pagamento (cartão ou PIX), sem expor `dados_anuncio` bruto;
    - responder com `Cache-Control: no-store` e 404 para id inexistente.
11. Front (`hub-de-servicos-front`):
    - adicionar ao grupo Marketing o submenu "Oportunidades de trabalho" e a rota interna de detalhe;
    - criar contratos, serviço HTTP e composable de pesquisa espelhando `usePesquisaUsuarios` (filtros na URL, página 20, proteção contra respostas fora de ordem, estados e paginação);
    - criar `OportunidadesPesquisa.vue` com os filtros e colunas acordados, usando os componentes existentes e layout responsivo;
    - criar `OportunidadeDetalhe.vue` com seções de oportunidade, empresa, vagas, localização, jornadas, serviços e pagamento completo, incluindo QR/código PIX recolhível e formatação `America/Sao_Paulo`/BRL;
    - preservar filtros e página ao abrir/voltar do detalhe;
    - adicionar testes Vitest de composable/páginas e manter `typecheck`, `lint`, `format:check` e `build`.
12. Android:
    - modelar `ModalidadeJornada` e `JornadaTrabalho` com validação local equivalente;
    - adicionar lista de jornadas ao rascunho e validar em `podeContinuar`;
    - montar a seção "Jornada de trabalho" depois das vagas, com modal por modalidade, campos condicionais, limite de 31, remoção e dicas;
    - apresentar o fluxo como três etapas "Trabalho", "Divulgação" e "Pagamento", com validação ao avançar, progresso acessível e rascunho preservado ao navegar para perfil/cartões;
    - enviar jornadas nos payloads de cartão e PIX e atualizar o rascunho;
    - centralizar a sugestão de agendamento de push e banner em agora + 10 minutos em `America/Sao_Paulo` (segundos zerados), usada ao ativar a modalidade e ao abrir novos seletores, sem sobrescrever escolhas existentes;
    - alterar o texto de `anuncio_confirmar` de "Continuar para o pagamento" para "Concluir", preservando estilo e comportamento;
    - atualizar testes unitários de rascunho/API, sugestão de horários e strings.
13. Atualizar `MapeamentoPersistenciaTest`, o README do backend e a documentação do front quando aplicável.
14. Executar validações da spec, registrar resultados em `validation.md` e revisar o plano durante a implementação autorizada pelo responsável.

## Decisões técnicas

- A persistência da contratação fica em um serviço próprio chamado dentro da transação existente de atualização do pagamento; não se usa evento assíncrono nem nova tabela de pagamento. Assim, pagamento confirmado e contratação são atômicos, e uma falha local não deixa `PAGO` sem contratação.
- A idempotência usa três camadas: bloqueio da linha do usuário (padrão já usado na persistência de pagamento), verificação de serviços existentes pela FK do pagamento e índices únicos parciais no banco.
- O snapshot continua em `dados_anuncio` (JSONB) nas tabelas de pagamento já existentes; a contratação materializa dados normalizados apenas quando o pagamento é confirmado, evitando duplicação antes da aprovação.
- A localização é copiada do perfil no momento da confirmação; vagas e jornadas vêm do snapshot do pagamento.
- A jornada é armazenada como data/horário locais em `America/Sao_Paulo`; agendamentos de serviço são armazenados como instantes (`TIMESTAMPTZ`).
- A chave de unicidade de jornada é um SHA-256 canônico porque o PostgreSQL local é 12 e não possui `NULLS NOT DISTINCT`.
- O botão "Concluir" mantém exatamente o mesmo handler e estados do botão atual; apenas o texto inicial muda.
- Os novos endpoints de leitura do app já entregam o contrato para o futuro menu lateral Android, mas nenhuma tela Android nova é criada agora.
- O front administrativo usa endpoints próprios em `/api/v1/admin/marketing/oportunidades`, com permissão `PLATAFORMA_ADMINISTRAR`, e não os endpoints do app, que são limitados à empresa autenticada.
- A pesquisa administrativa usa `exists` para filtrar tabelas filhas e carrega vagas, jornadas e resumos de serviços em lote pelos ids da página; a situação de execução é agregada e vira `MISTA` quando os serviços divergem.

## Arquivos previstos

Backend:
- `dto/app/JornadaTrabalhoDTO.java` (ou registro compartilhado equivalente), `PagamentoAnuncioDTO.java`, `PagamentoPixDTO.java`, novos DTOs de leitura em `dto/app/`.
- `service/app/JornadaTrabalhoValidador.java`, `ContratacaoService.java` (nome final conforme padrão do projeto).
- `entity/app/` e `repository/app/`: entidades e repositórios das quatro novas tabelas.
- `service/app/PagamentoAnuncioService.java`, `PagamentoAnuncioPersistencia.java`, `PagamentoPixService.java`, `PagamentoAnuncioPixPersistencia.java`.
- `controller/app/OportunidadeAppController.java`, `config/autenticacao/SegurancaWeb.java`.
- `controller/administracao/AdministracaoOportunidadeController.java`, `service/administracao/AdministracaoOportunidadeService.java` (nome final conforme padrão do projeto), DTOs administrativos em `dto/administracao/` ou `dto/marketing/`.
- Consultas de pesquisa/resumo em `repository/app/` ou repositório específico, com projeções para evitar N+1.
- `resources/db/migration/anuncio/oportunidade-servicos-contratados.xml` e inclusão em `db.changelog-master.xml`.
- `README.md`, testes unitários e de integração PostgreSQL e `MapeamentoPersistenciaTest`.

Front (`hub-de-servicos-front`):
- `src/app/router/menu.ts`.
- `src/modules/marketing/contratos.ts` (ou contratos próprios de oportunidades).
- `src/modules/marketing/services/oportunidadesApi.ts`.
- `src/modules/marketing/composables/usePesquisaOportunidades.ts`.
- `src/modules/marketing/pages/OportunidadesPesquisa.vue` e `OportunidadeDetalhe.vue`.
- Testes Vitest dos contratos, composable e páginas.

Android:
- `ui/AnuncioVaga.kt`, `ui/EncontrarTrabalhadorView.kt`, `ui/AutenticacaoModel.kt`.
- `auth/ApiAutenticacao.kt`.
- `res/values/strings.xml`.
- Testes unitários existentes de rascunho, tela e API.

## Riscos e pontos de atenção

- O botão "Concluir" não pode alterar a navegação nem a criação de idempotência do fluxo atual.
- O formulário atual usa `LocalDateTime.now()` do aparelho para push/banner; tanto a sugestão de +10 minutos quanto a validação da jornada devem usar `America/Sao_Paulo` explicitamente para não depender do fuso do emulador. A sugestão não altera a validação do backend.
- A confirmação PIX pode chegar por webhook e por consulta; ambas precisam da mesma proteção idempotente e transacional.
- Pagamentos antigos sem jornadas no snapshot não podem quebrar a leitura/consulta; devem ser ignorados na materialização com log seguro.
- O teste instrumentado Android pode continuar sujeito ao ANR de inicialização já observado; nesse caso o resultado deve ser registrado em `validation.md` sem alegar validação visual.
- A pesquisa administrativa envolve tabelas filhas; consultas ingênuas podem gerar N+1 e paginação incorreta por `join` com duplicação. Usar `exists` nos filtros e carregamento em lote por ids da página.
- O front atual não possui biblioteca de datas/valores; usar `Intl` nativo com `America/Sao_Paulo` e BRL para não adicionar dependência.
- O detalhe exibe QR/código PIX persistidos em seção recolhível; não exibir `dados_anuncio` bruto nem qualquer segredo/credencial.
