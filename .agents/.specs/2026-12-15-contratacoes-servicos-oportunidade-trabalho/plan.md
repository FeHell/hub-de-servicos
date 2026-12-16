# Plano: contratações de serviços e oportunidade de trabalho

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
10. Android:
    - modelar `ModalidadeJornada` e `JornadaTrabalho` com validação local equivalente;
    - adicionar lista de jornadas ao rascunho e validar em `podeContinuar`;
    - montar a seção "Jornada de trabalho" depois das vagas, com modal por modalidade, campos condicionais, limite de 31, remoção e dicas;
    - enviar jornadas nos payloads de cartão e PIX e atualizar o rascunho;
    - centralizar a sugestão de agendamento de push e banner em agora + 10 minutos em `America/Sao_Paulo` (segundos zerados), usada ao ativar a modalidade e ao abrir novos seletores, sem sobrescrever escolhas existentes;
    - alterar o texto de `anuncio_confirmar` de "Continuar para o pagamento" para "Concluir", preservando estilo e comportamento;
    - atualizar testes unitários de rascunho/API, sugestão de horários e strings.
11. Atualizar `MapeamentoPersistenciaTest` e o README do backend com o modelo, endpoints e regras.
12. Executar validações da spec, registrar resultados em `validation.md` e revisar o plano com o responsável antes de qualquer implementação.

## Decisões técnicas

- A persistência da contratação fica em um serviço próprio chamado dentro da transação existente de atualização do pagamento; não se usa evento assíncrono nem nova tabela de pagamento. Assim, pagamento confirmado e contratação são atômicos, e uma falha local não deixa `PAGO` sem contratação.
- A idempotência usa três camadas: bloqueio da linha do usuário (padrão já usado na persistência de pagamento), verificação de serviços existentes pela FK do pagamento e índices únicos parciais no banco.
- O snapshot continua em `dados_anuncio` (JSONB) nas tabelas de pagamento já existentes; a contratação materializa dados normalizados apenas quando o pagamento é confirmado, evitando duplicação antes da aprovação.
- A localização é copiada do perfil no momento da confirmação; vagas e jornadas vêm do snapshot do pagamento.
- A jornada é armazenada como data/horário locais em `America/Sao_Paulo`; agendamentos de serviço são armazenados como instantes (`TIMESTAMPTZ`).
- A chave de unicidade de jornada é um SHA-256 canônico porque o PostgreSQL local é 12 e não possui `NULLS NOT DISTINCT`.
- O botão "Concluir" mantém exatamente o mesmo handler e estados do botão atual; apenas o texto inicial muda.
- Os novos endpoints de leitura já entregam o contrato para o futuro menu lateral, mas nenhuma tela nova é criada agora.

## Arquivos previstos

Backend:
- `dto/app/JornadaTrabalhoDTO.java` (ou registro compartilhado equivalente), `PagamentoAnuncioDTO.java`, `PagamentoPixDTO.java`, novos DTOs de leitura em `dto/app/`.
- `service/app/JornadaTrabalhoValidador.java`, `ContratacaoService.java` (nome final conforme padrão do projeto).
- `entity/app/` e `repository/app/`: entidades e repositórios das quatro novas tabelas.
- `service/app/PagamentoAnuncioService.java`, `PagamentoAnuncioPersistencia.java`, `PagamentoPixService.java`, `PagamentoAnuncioPixPersistencia.java`.
- `controller/app/OportunidadeAppController.java`, `config/autenticacao/SegurancaWeb.java`.
- `resources/db/migration/anuncio/oportunidade-servicos-contratados.xml` e inclusão em `db.changelog-master.xml`.
- `README.md`, testes unitários e de integração PostgreSQL e `MapeamentoPersistenciaTest`.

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
