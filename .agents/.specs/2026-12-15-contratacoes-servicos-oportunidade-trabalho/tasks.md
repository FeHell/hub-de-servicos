# Tasks: contratações de serviços e oportunidade de trabalho

## Planejamento

- [x] Esclarecer regras de negócio com o responsável (modalidade do intervalo, datas passadas, fuso, jornada noturna, persistência, granularidade de banner, oportunidade, jornadas, vínculo com pagamento, situações, endpoints e posição do formulário).
- [ ] Aprovar esta spec, o plano e as tasks antes de iniciar a implementação.

## Backend

- [ ] Criar DTO de jornada e validador único aplicado aos pedidos de cartão e PIX.
- [ ] Incluir `jornadas` no hash canônico e no snapshot `dados_anuncio` dos dois fluxos.
- [ ] Criar enums e entidades de oportunidade, vaga, jornada e serviço contratado.
- [ ] Criar repositórios com consultas por pagamento, oportunidade, usuário e aplicação.
- [ ] Criar migration Liquibase com tabelas, FKs, checks, unicidades e índices; incluir no changelog master.
- [ ] Validar changelog e prévia SQL; aplicar em `hub_de_servicos/public`; validar mapeamento com `ddl-auto=validate` e Liquibase.
- [ ] Implementar materialização da contratação na mesma transação da confirmação `PAGO` do cartão e do PIX.
- [ ] Implementar idempotência por bloqueio de usuário, verificação por pagamento e índices únicos; garantir rollback em falha.
- [ ] Criar endpoints `GET /api/v1/app/oportunidades` e `GET /api/v1/app/oportunidades/{id}` e regras de acesso.
- [ ] Atualizar testes de mapeamento, serviços, integração PostgreSQL e README.

## Android

- [ ] Modelar modalidade e jornada com validação local em `America/Sao_Paulo`.
- [ ] Adicionar jornadas ao rascunho, à validação de continuidade e aos payloads de cartão e PIX.
- [ ] Montar a seção "Jornada de trabalho" depois das vagas, com modal por modalidade, campos condicionais, limite de 31, remoção e dicas.
- [ ] Sugerir push e banner para 10 minutos no futuro em `America/Sao_Paulo` ao ativar a modalidade e ao abrir novos seletores, sem sobrescrever escolhas existentes.
- [ ] Alterar o texto do botão para "Concluir", preservando visual, posição e comportamento.
- [ ] Adicionar/atualizar strings e testes unitários.

## Validação e encerramento

- [ ] Executar build e testes do backend e do Android.
- [ ] Executar testes de integração PostgreSQL da contratação e dos endpoints de leitura.
- [ ] Validar a tela no emulador, se disponível, sem mascarar falhas de ambiente.
- [ ] Preencher `validation.md` com evidências e divergências.
