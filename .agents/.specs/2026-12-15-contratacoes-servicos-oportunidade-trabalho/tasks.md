# Tasks: contratações de serviços e oportunidade de trabalho

As tarefas de execução automática de PUSH estão no [monitor de serviços contratados](../2026-12-17-monitor-servicos-contratados/tasks.md).

## Alternância entre PIX e cartão

- [x] Liberar as trocas no Android até a conclusão e limpar a tentativa anterior, inclusive ao tocar novamente em PIX.
- [x] Criar um PIX por nova seleção e manter idempotência para repetições técnicas e consulta por ID.
- [x] Tentar cancelar em segundo plano apenas o PIX anterior, sem bloquear o novo pagamento em caso de falha.
- [x] Verificar os dois projetos e registrar as evidências e os limites da validação em [validation.md](validation.md).

## Planejamento

- [x] Confirmar as regras de jornada, pagamento, persistência, consulta, administração e experiência do Android.
- [x] Aprovar a spec e o plano; o responsável autorizou concluir o fluxo e reorganizar "Encontrar trabalhador".
- [x] Criar e vincular as cinco skills de projeto solicitadas.

## Backend

- [x] Criar DTO e validador único da jornada para cartão e PIX.
- [x] Incluir jornadas no hash canônico de idempotência e no snapshot `dados_anuncio` dos dois pagamentos.
- [x] Criar entidades, enums, repositórios, constraints, índices e migration Liquibase para oportunidade, vaga, jornada e serviço contratado.
- [x] Incluir a migration no changelog, validar e aplicar em `hub_de_servicos/public`; confirmar histórico e mapeamento JPA com `ddl-auto=validate`.
- [x] Materializar oportunidade e serviços na mesma transação que confirma o pagamento `PAGO`, com cópia de vagas/localização, valores e períodos do snapshot.
- [x] Implementar proteção contra duplicidade e rollback em falha na gravação local.
- [x] Criar os endpoints de lista/detalhe do app, limitados à empresa e aplicação autenticadas.
- [x] Criar os endpoints administrativos de lista/detalhe, filtros, paginação, consultas em lote, controle de permissão e `no-store`.
- [x] Atualizar documentação e acrescentar testes unitários, de mapeamento e de integração PostgreSQL.
- [ ] Executar os testes de integração PostgreSQL; não executados porque gravam no banco, conforme restrição já definida pelo responsável.

## Front (`hub-de-servicos-front`)

- [x] Adicionar "Marketing > Oportunidades de trabalho" e rota interna de detalhe.
- [x] Criar contratos, serviço HTTP, composable de pesquisa, sincronização dos filtros com a URL e paginação.
- [x] Criar pesquisa responsiva com filtros, ordenação, contagem, estados de carregamento/erro/vazio e paginação.
- [x] Criar detalhe com empresa, aplicação, vagas, localização, jornadas, serviços e dados de pagamento, mantendo QR/código PIX recolhível.
- [x] Preservar filtros e página ao voltar do detalhe e acrescentar testes de página.
- [x] `typecheck`, `build`, testes Vitest das duas páginas e lint/formatação direcionados aos arquivos alterados.
- [x] Verificações globais: a suíte tem 3 falhas preexistentes em `UsuarioFormulario.test.ts`; lint global aponta falha preexistente em `EnderecoCredenciamentoFormulario.vue` e avisos em `CampoTexto.vue`; `format:check` aponta dois arquivos de configuração de anúncio não alterados nesta atividade.

## Android

- [x] Modelar modalidades e jornadas, incluindo validação no fuso `America/Sao_Paulo` e limite de 31.
- [x] Adicionar jornadas ao rascunho, validação, pedidos de cartão/PIX e testes de contrato.
- [x] Criar formulário de jornada por modalidade com campos condicionais, revisão, remoção e limite.
- [x] Reorganizar "Encontrar trabalhador" em etapas Trabalho, Divulgação e Pagamento, preservando rascunho e etapa atual.
- [x] Manter progresso e mensagens de etapa acessíveis por descrição sem depender somente de cor.
- [x] Sugerir push/banner para agora + 10 minutos no fuso de São Paulo sem sobrescrever escolhas existentes.
- [x] Mudar o texto final para "Concluir" sem trocar o handler de pagamento.
- [x] Reestruturar "Adicionar jornada": título centralizado em negrito, margens internas, seleção em cartões e switch para horário final opcional.
- [x] Animar a troca de etapas com saída à esquerda/entrada à direita e inverter a direção ao voltar, respeitando a opção de animação do sistema.
- [x] Ao selecionar PIX na etapa Pagamento, criar a cobrança se os dados estiverem válidos, exibir imagem/código assim que retornarem e apresentar estado de processamento se o provedor ainda não retornou dados.
- [x] Trocar para cartão sem confirmação; ao iniciar o pagamento com cartão, tentar cancelar em segundo plano qualquer PIX aberto do usuário/aplicação, sem aguardar a resposta; permitir o cartão mesmo se a tentativa falhar e manter idempotência independente por método.
- [x] Expor imagem do QR PIX por endpoint autenticado do backend, usando a credencial do ambiente global e validando a cobrança do usuário/aplicação.
- [ ] Confirmar no emulador e com resposta real da Pagar.me que o QR é exibido e que a falha de cancelamento PIX não bloqueia cartão.
- [x] `./gradlew clean testDebugUnitTest assembleDebug` passou; o APK foi instalado no emulador.
- [x] Recompilar APK debug e fontes instrumentadas após os ajustes finais: `./gradlew :app:assembleDebug :app:compileDebugAndroidTestKotlin` passou sem executar testes.
- [ ] Inspecionar visual e funcionalmente os refinamentos no emulador: pendente, pois `adb devices -l` reconheceu o Pixel e o app instalou, mas o Android Studio manteve o painel "Running Devices" vazio e não expôs a tela pela automação.

## Validação e encerramento

- [x] Executar build do backend, testes unitários sem PostgreSQL, testes de mapeamento e inicialização com validação de schema.
- [x] Validar a migration e confirmar que o changelog não tinha alterações pendentes no banco local autorizado.
- [x] Executar `typecheck`, `build` e testes direcionados do front; registrar falhas globais fora do escopo.
- [x] Executar build e testes unitários do Android.
- [ ] Executar testes PostgreSQL de integração; bloqueados pela restrição de não gravar via testes.
- [ ] Concluir verificação visual no emulador e inspeção visual da tela administrativa.
- [x] Registrar comandos, resultados e limites de validação em `validation.md`.
