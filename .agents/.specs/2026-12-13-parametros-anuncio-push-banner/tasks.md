# Tarefas — parâmetros de preço do anúncio

- [x] Inspecionar a tela Android “Encontrar trabalhador” e identificar os valores e o estado atual do fluxo.
- [x] Definir os quatro parâmetros e seus valores padrão na especificação.
- [x] Criar migration com os defaults em `configuracao_sistema` e incluí-la no changelog master.
- [x] Implementar consulta/atualização administrativa, validação e auditoria no backend.
- [x] Expor consulta autenticada dos parâmetros para o app Android, sem cache.
- [x] Liberar explicitamente o endpoint Android na cadeia de segurança para usuários autenticados.
- [x] Adicionar seção editável à página “Configurações do sistema”.
- [x] Aplicar máscara monetária nos preços de push e banner, normalizando novamente para decimal no payload.
- [x] Carregar os parâmetros no Android e substituir valores fixos em preço, duração, limite e total.
- [x] Validar changelog/prévia, confirmar o destino local e aplicar a migration autorizada.
- [x] Executar builds e revisão final; registrar resultados e limitações de validação visual.

## Validação

- Backend: `mvn -DskipTests package` concluiu com sucesso após a correção de segurança. Não executei suítes de teste.
- Front: `npm run build` concluiu com sucesso (inclui `vue-tsc --noEmit`), inclusive após a máscara monetária.
- Android: `./gradlew :app:assembleDebug` concluiu com sucesso; o APK foi empacotado.
- Liquibase `validate` e `update-sql` passaram. A prévia inseria apenas os quatro valores esperados; confirmei que serviço/chaves/IDs ainda não existiam.
- Migration aplicada em `hub_de_servicos/public`: 1 changeset executado (43 no histórico, antes eram 42), 4 configurações gravadas com defaults `10.00`, `5.00`, `10` e `12`.
- Backend iniciado com perfil `local`, Liquibase desativado somente nessa inicialização pós-migration, porta aleatória e `ddl-auto: validate`; Hibernate inicializou e o servidor iniciou sem erro. O processo foi encerrado normalmente.
- Não houve navegação interativa no painel nem execução do app em emulador/dispositivo para exercitar salvamento e leitura visual. A implementação foi compilada, e a migration/schema foram validados; a validação manual de interface permanece pendente.
- Diagnóstico posterior da falha Android: `GET /api/v1/app/anuncios/configuracao` não estava na lista de rotas autenticadas e caía no `denyAll` final. A cadeia agora a autoriza para sessões autenticadas. Smoke check sem token retornou HTTP 401 com `WWW-Authenticate: Bearer` (desafio de autenticação esperado, em vez do HTTP 403 anterior).
